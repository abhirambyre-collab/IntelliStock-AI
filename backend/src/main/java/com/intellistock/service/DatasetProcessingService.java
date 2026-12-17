package com.intellistock.service;

import com.intellistock.dto.*;
import com.intellistock.entity.*;
import com.intellistock.exception.BadRequestException;
import com.intellistock.exception.DuplicateImportException;
import com.intellistock.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Orchestrates Phase 5 dataset cleaning, normalization, deduplication,
 * transactional MySQL persistence (categories, products, sales_records),
 * and audit history tracking.
 */
@Service
public class DatasetProcessingService {

    private static final int BATCH_SIZE = 500;

    private final DatasetRepository datasetRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final SalesRecordRepository salesRecordRepository;
    private final DatasetProcessingHistoryRepository historyRepository;
    private final DatasetService datasetService;
    private final TransactionTemplate transactionTemplate;

    public DatasetProcessingService(
        DatasetRepository datasetRepository,
        CategoryRepository categoryRepository,
        ProductRepository productRepository,
        SalesRecordRepository salesRecordRepository,
        DatasetProcessingHistoryRepository historyRepository,
        DatasetService datasetService,
        TransactionTemplate transactionTemplate
    ) {
        this.datasetRepository = datasetRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.salesRecordRepository = salesRecordRepository;
        this.historyRepository = historyRepository;
        this.datasetService = datasetService;
        this.transactionTemplate = transactionTemplate;
    }

    /**
     * Cleans and stores all validated categories, products, and sales records
     * for the given dataset inside a single atomic database transaction.
     */
    public ProcessingSummaryResponse processDataset(Long datasetId) {
        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);

        if (dataset.getStatus() == DatasetStatus.PROCESSED || dataset.getStatus() == DatasetStatus.ANALYZED) {
            throw new DuplicateImportException(
                "Dataset #" + datasetId + " (" + dataset.getDatasetName() + ") has already been processed and stored in MySQL. " +
                "Duplicate import was prevented."
            );
        }

        LocalDateTime startedAt = LocalDateTime.now();
        ParsedDatasetResult parsed;
        try {
            parsed = datasetService.parseStoredFile(dataset);
        } catch (RuntimeException ex) {
            recordFailureHistory(datasetId, startedAt, ex.getMessage());
            throw ex;
        }

        if (parsed.getRows().isEmpty()) {
            String msg = "Cannot process dataset #" + datasetId + ": no valid records found.";
            recordFailureHistory(datasetId, startedAt, msg);
            throw new BadRequestException(msg);
        }

        try {
            return transactionTemplate.execute(status -> persistCleanedDataset(datasetId, parsed, startedAt));
        } catch (RuntimeException ex) {
            recordFailureHistory(datasetId, startedAt, "Database transaction failed while storing dataset records.");
            throw ex;
        }
    }

    private ProcessingSummaryResponse persistCleanedDataset(
        Long datasetId,
        ParsedDatasetResult parsed,
        LocalDateTime startedAt
    ) {
        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);

        // Remove any incomplete rows left over from a previously failed attempt
        salesRecordRepository.deleteByDatasetId(datasetId);
        productRepository.deleteByDatasetId(datasetId);
        categoryRepository.deleteByDatasetId(datasetId);

        // 1. Deduplicate and persist normalized Categories
        Map<String, Category> categoryMap = new LinkedHashMap<>();
        for (ParsedSalesRow row : parsed.getRows()) {
            String catKey = row.getCategory().toLowerCase(Locale.ROOT);
            categoryMap.computeIfAbsent(catKey, k -> new Category(dataset, row.getCategory()));
        }
        List<Category> savedCategories = categoryRepository.saveAll(categoryMap.values());
        Map<String, Category> savedCategoryLookup = new HashMap<>();
        for (Category cat : savedCategories) {
            savedCategoryLookup.put(cat.getName().toLowerCase(Locale.ROOT), cat);
        }

        // 2. Deduplicate Products and keep the latest stock/price snapshot by saleDate
        Map<String, Product> productMap = new LinkedHashMap<>();
        Map<String, LocalDate> latestProductDate = new HashMap<>();

        for (ParsedSalesRow row : parsed.getRows()) {
            String productCode = row.getProductId();
            Category categoryEntity = savedCategoryLookup.get(row.getCategory().toLowerCase(Locale.ROOT));

            Product existing = productMap.get(productCode);
            if (existing == null) {
                Product product = new Product();
                product.setDataset(dataset);
                product.setCategoryRef(categoryEntity);
                product.setProductCode(productCode);
                product.setProductName(row.getProductName());
                product.setCategory(row.getCategory());
                product.setUnitPrice(row.getUnitPrice());
                product.setCurrentStock(row.getCurrentStock());
                product.setSupplierLeadTime(row.getSupplierLeadTime());
                productMap.put(productCode, product);
                latestProductDate.put(productCode, row.getDate());
            } else {
                LocalDate prevDate = latestProductDate.get(productCode);
                if (prevDate == null || !row.getDate().isBefore(prevDate)) {
                    existing.setProductName(row.getProductName());
                    existing.setCategory(row.getCategory());
                    existing.setCategoryRef(categoryEntity);
                    existing.setUnitPrice(row.getUnitPrice());
                    existing.setCurrentStock(row.getCurrentStock());
                    existing.setSupplierLeadTime(row.getSupplierLeadTime());
                    latestProductDate.put(productCode, row.getDate());
                }
            }
        }

        List<Product> savedProducts = productRepository.saveAll(productMap.values());
        Map<String, Product> savedProductLookup = new HashMap<>();
        for (Product p : savedProducts) {
            savedProductLookup.put(p.getProductCode(), p);
        }

        // 3. Build and batch-persist SalesRecord rows
        List<SalesRecord> batch = new ArrayList<>(BATCH_SIZE);
        int storedSalesCount = 0;
        for (ParsedSalesRow row : parsed.getRows()) {
            Product product = savedProductLookup.get(row.getProductId());
            SalesRecord sr = new SalesRecord();
            sr.setDataset(dataset);
            sr.setProduct(product);
            sr.setSaleDate(row.getDate());
            sr.setQuantitySold(row.getQuantitySold());
            sr.setUnitPrice(row.getUnitPrice());
            sr.setRevenue(row.getRevenue());
            sr.setStockSnapshot(row.getCurrentStock());
            batch.add(sr);
            storedSalesCount++;

            if (batch.size() >= BATCH_SIZE) {
                salesRecordRepository.saveAll(batch);
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            salesRecordRepository.saveAll(batch);
            batch.clear();
        }

        // 4. Update Dataset metadata & status
        LocalDateTime completedAt = LocalDateTime.now();
        dataset.setTotalRows(parsed.getTotalRows());
        dataset.setValidRows(parsed.getValidRows());
        dataset.setDuplicateRowsSkipped(parsed.getDuplicateRowsSkipped());
        dataset.setInvalidRowsSkipped(parsed.getInvalidRowsSkipped());
        dataset.setStatus(DatasetStatus.PROCESSED);
        dataset.setErrorMessage(null);
        dataset.setProcessedAt(completedAt);
        datasetRepository.save(dataset);

        // 5. Record DatasetProcessingHistory audit entry
        String summaryMsg = String.format(
            "Processed %d row(s): stored %d sales records, %d unique products, and %d categories (%d duplicates skipped, %d invalid rejected).",
            parsed.getTotalRows(),
            storedSalesCount,
            savedProducts.size(),
            savedCategories.size(),
            parsed.getDuplicateRowsSkipped(),
            parsed.getInvalidRowsSkipped()
        );

        DatasetProcessingHistory history = new DatasetProcessingHistory();
        history.setDataset(dataset);
        history.setStatus("COMPLETED");
        history.setTotalRecordsProcessed(parsed.getTotalRows());
        history.setStoredRecordsCount(storedSalesCount);
        history.setProductsStoredCount(savedProducts.size());
        history.setCategoriesStoredCount(savedCategories.size());
        history.setRejectedRecordsCount(parsed.getInvalidRowsSkipped());
        history.setDuplicateRecordsCount(parsed.getDuplicateRowsSkipped());
        history.setSkippedRecordsCount(parsed.getInvalidRowsSkipped() + parsed.getDuplicateRowsSkipped());
        history.setMessage(summaryMsg);
        history.setStartedAt(startedAt);
        history.setCompletedAt(completedAt);
        historyRepository.save(history);

        return buildSummaryResponse(dataset, history, parsed.getWarnings());
    }

    private void recordFailureHistory(Long datasetId, LocalDateTime startedAt, String errorMessage) {
        transactionTemplate.executeWithoutResult(status -> {
            datasetRepository.findById(datasetId).ifPresent(ds -> {
                ds.setStatus(DatasetStatus.FAILED);
                ds.setErrorMessage(errorMessage);
                datasetRepository.save(ds);

                DatasetProcessingHistory failedHistory = new DatasetProcessingHistory();
                failedHistory.setDataset(ds);
                failedHistory.setStatus("FAILED");
                failedHistory.setTotalRecordsProcessed(ds.getTotalRows());
                failedHistory.setMessage(errorMessage);
                failedHistory.setStartedAt(startedAt);
                failedHistory.setCompletedAt(LocalDateTime.now());
                historyRepository.save(failedHistory);
            });
        });
    }

    @Transactional(readOnly = true)
    public ProcessingStatusResponse getProcessingStatus(Long datasetId) {
        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);
        Optional<DatasetProcessingHistory> latest = historyRepository.findTopByDatasetIdOrderByStartedAtDesc(datasetId);

        return new ProcessingStatusResponse(
            dataset.getId(),
            dataset.getDatasetName(),
            dataset.getStatus(),
            latest.map(DatasetProcessingHistory::getStatus).orElse("NOT_STARTED"),
            latest.map(DatasetProcessingHistory::getMessage)
                .orElse("Dataset is uploaded and waiting to be processed."),
            dataset.getProcessedAt()
        );
    }

    @Transactional(readOnly = true)
    public ProcessingSummaryResponse getProcessingSummary(Long datasetId) {
        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);
        Optional<DatasetProcessingHistory> latest = historyRepository.findTopByDatasetIdOrderByStartedAtDesc(datasetId);

        if (latest.isPresent()) {
            return buildSummaryResponse(dataset, latest.get(), Collections.emptyList());
        }

        ProcessingSummaryResponse fallback = new ProcessingSummaryResponse();
        fallback.setDatasetId(dataset.getId());
        fallback.setDatasetName(dataset.getDatasetName());
        fallback.setDatasetStatus(dataset.getStatus());
        fallback.setProcessingStatus("NOT_STARTED");
        fallback.setTotalRecordsProcessed(dataset.getTotalRows());
        fallback.setStoredSalesRecords((int) salesRecordRepository.countByDatasetId(datasetId));
        fallback.setProductsStored((int) productRepository.countByDatasetId(datasetId));
        fallback.setCategoriesStored((int) categoryRepository.countByDatasetId(datasetId));
        fallback.setRejectedRecords(dataset.getInvalidRowsSkipped());
        fallback.setDuplicateRecords(dataset.getDuplicateRowsSkipped());
        fallback.setSkippedRecords(dataset.getInvalidRowsSkipped() + dataset.getDuplicateRowsSkipped());
        fallback.setMessage("Dataset has not been processed into database tables yet.");
        fallback.setCleaningNotes(Collections.emptyList());
        fallback.setCompletedAt(dataset.getProcessedAt());
        return fallback;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getProcessedProducts(Long datasetId) {
        datasetService.findDatasetOrThrow(datasetId);
        return productRepository.findByDatasetIdOrderByProductNameAsc(datasetId)
            .stream()
            .map(ProductResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public PagedSalesResponse getProcessedSalesRecords(Long datasetId, int page, int size, Long productId) {
        datasetService.findDatasetOrThrow(datasetId);

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize);

        if (productId != null) {
            List<SalesRecord> productSales = salesRecordRepository.findByDatasetIdAndProductIdOrderBySaleDateAsc(datasetId, productId);
            int fromIndex = Math.min(safePage * safeSize, productSales.size());
            int toIndex = Math.min(fromIndex + safeSize, productSales.size());
            List<SalesRecordResponse> slice = productSales.subList(fromIndex, toIndex).stream()
                .map(SalesRecordResponse::fromEntity)
                .toList();
            int totalPages = (int) Math.ceil((double) productSales.size() / safeSize);
            return new PagedSalesResponse(slice, safePage, safeSize, productSales.size(), totalPages);
        }

        Page<SalesRecord> pageResult = salesRecordRepository.findByDatasetIdOrderBySaleDateDescIdDesc(datasetId, pageable);
        List<SalesRecordResponse> items = pageResult.getContent().stream()
            .map(SalesRecordResponse::fromEntity)
            .toList();

        return new PagedSalesResponse(
            items,
            pageResult.getNumber(),
            pageResult.getSize(),
            pageResult.getTotalElements(),
            pageResult.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public List<ProcessingHistoryResponse> getProcessingHistory(Long datasetId) {
        datasetService.findDatasetOrThrow(datasetId);
        return historyRepository.findByDatasetIdOrderByStartedAtDesc(datasetId)
            .stream()
            .map(ProcessingHistoryResponse::fromEntity)
            .toList();
    }

    private ProcessingSummaryResponse buildSummaryResponse(
        Dataset dataset,
        DatasetProcessingHistory history,
        List<String> cleaningNotes
    ) {
        ProcessingSummaryResponse response = new ProcessingSummaryResponse();
        response.setDatasetId(dataset.getId());
        response.setDatasetName(dataset.getDatasetName());
        response.setDatasetStatus(dataset.getStatus());
        response.setProcessingStatus(history.getStatus());
        response.setTotalRecordsProcessed(history.getTotalRecordsProcessed());
        response.setStoredSalesRecords(history.getStoredRecordsCount());
        response.setProductsStored(history.getProductsStoredCount());
        response.setCategoriesStored(history.getCategoriesStoredCount());
        response.setRejectedRecords(history.getRejectedRecordsCount());
        response.setDuplicateRecords(history.getDuplicateRecordsCount());
        response.setSkippedRecords(history.getSkippedRecordsCount());
        response.setMessage(history.getMessage());
        response.setCleaningNotes(cleaningNotes);
        response.setStartedAt(history.getStartedAt());
        response.setCompletedAt(history.getCompletedAt());
        return response;
    }
}
