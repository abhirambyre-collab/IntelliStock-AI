package com.intellistock.service;

import com.intellistock.client.MlServiceClient;
import com.intellistock.dto.*;
import com.intellistock.entity.*;
import com.intellistock.exception.BadRequestException;
import com.intellistock.repository.AnomalyRecordRepository;
import com.intellistock.repository.ProductRepository;
import com.intellistock.repository.SalesRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.*;

/**
 * Orchestrates Statistical Z-Score & IsolationForest sales anomaly detection
 * via Python FastAPI and persists detected anomaly alerts in MySQL.
 */
@Service
public class AnomalyService {

    private final DatasetService datasetService;
    private final DatasetProcessingService processingService;
    private final ProductRepository productRepository;
    private final SalesRecordRepository salesRecordRepository;
    private final AnomalyRecordRepository anomalyRepository;
    private final MlServiceClient mlServiceClient;
    private final TransactionTemplate transactionTemplate;

    public AnomalyService(
        DatasetService datasetService,
        DatasetProcessingService processingService,
        ProductRepository productRepository,
        SalesRecordRepository salesRecordRepository,
        AnomalyRecordRepository anomalyRepository,
        MlServiceClient mlServiceClient,
        TransactionTemplate transactionTemplate
    ) {
        this.datasetService = datasetService;
        this.processingService = processingService;
        this.productRepository = productRepository;
        this.salesRecordRepository = salesRecordRepository;
        this.anomalyRepository = anomalyRepository;
        this.mlServiceClient = mlServiceClient;
        this.transactionTemplate = transactionTemplate;
    }

    /**
     * Runs anomaly detection via FastAPI and persists results in anomaly_records.
     */
    public DatasetAnomaliesResponse detectAndSaveAnomalies(Long datasetId) {
        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);

        if (dataset.getStatus() == DatasetStatus.UPLOADED || salesRecordRepository.countByDatasetId(datasetId) == 0) {
            processingService.processDataset(datasetId);
        }

        List<Product> products = productRepository.findByDatasetIdOrderByProductNameAsc(datasetId);
        List<SalesRecord> salesRecords = salesRecordRepository.findWithProductByDatasetIdOrderBySaleDateAsc(datasetId);

        if (products.isEmpty() || salesRecords.isEmpty()) {
            throw new BadRequestException("Dataset #" + datasetId + " has no processed records for anomaly detection.");
        }

        MlForecastRequest mlRequest = buildMlRequest(datasetId, products, salesRecords);
        MlAnomalyResponse mlResponse = mlServiceClient.requestAnomalies(mlRequest);

        Map<String, Product> productByCode = new HashMap<>();
        for (Product p : products) {
            productByCode.put(p.getProductCode(), p);
        }

        transactionTemplate.executeWithoutResult(status -> {
            anomalyRepository.deleteByDatasetId(datasetId);
            Dataset managedDataset = datasetService.findDatasetOrThrow(datasetId);

            List<AnomalyRecord> entities = new ArrayList<>();
            for (MlAnomalyResponse.MlAnomalyItem item : mlResponse.getAnomalies()) {
                Product product = productByCode.get(item.getProductCode());
                if (product == null) {
                    continue;
                }
                AnomalyRecord record = new AnomalyRecord();
                record.setDataset(managedDataset);
                record.setProduct(product);
                record.setAnomalyDate(LocalDate.parse(item.getAnomalyDate()));
                record.setActualQuantity(item.getActualQuantity());
                record.setExpectedQuantity(item.getExpectedQuantity());
                record.setDeviationScore(item.getDeviationScore());
                record.setAnomalyType(item.getAnomalyType());
                record.setDetectionMethod(item.getDetectionMethod());
                record.setReason(truncate(item.getReason(), 500));
                entities.add(record);
            }
            anomalyRepository.saveAll(entities);
        });

        return getAnomalies(datasetId, null);
    }

    @Transactional(readOnly = true)
    public DatasetAnomaliesResponse getAnomalies(Long datasetId, String typeFilter) {
        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);
        List<AnomalyRecord> stored = anomalyRepository.findByDatasetIdOrderByAnomalyDateDesc(datasetId);

        DatasetAnomaliesResponse response = new DatasetAnomaliesResponse();
        response.setDatasetId(dataset.getId());
        response.setDatasetName(dataset.getDatasetName());

        // Scanned is true if anomalies exist OR dataset has reached ANALYZED status (meaning 0 anomalies found)
        boolean hasScanned = !stored.isEmpty() || dataset.getStatus() == DatasetStatus.ANALYZED;
        response.setScanned(hasScanned);

        int spikes = 0;
        int drops = 0;
        List<AnomalyRecordDto> filtered = new ArrayList<>();

        for (AnomalyRecord rec : stored) {
            if ("SPIKE".equalsIgnoreCase(rec.getAnomalyType())) {
                spikes++;
            } else {
                drops++;
            }
            if (typeFilter == null || typeFilter.isBlank()
                || rec.getAnomalyType().equalsIgnoreCase(typeFilter.trim())) {
                filtered.add(AnomalyRecordDto.fromEntity(rec));
            }
        }

        response.setTotalAnomalies(stored.size());
        response.setSpikeCount(spikes);
        response.setDropCount(drops);
        response.setAnomalies(filtered);
        return response;
    }

    private MlForecastRequest buildMlRequest(Long datasetId, List<Product> products, List<SalesRecord> salesRecords) {
        List<MlForecastRequest.MlProductDto> mlProducts = products.stream().map(p -> {
            MlForecastRequest.MlProductDto dto = new MlForecastRequest.MlProductDto();
            dto.setProductId(p.getId());
            dto.setProductCode(p.getProductCode());
            dto.setProductName(p.getProductName());
            dto.setCategory(p.getCategory());
            dto.setUnitPrice(p.getUnitPrice().doubleValue());
            dto.setCurrentStock(p.getCurrentStock());
            dto.setSupplierLeadTime(p.getSupplierLeadTime());
            return dto;
        }).toList();

        List<MlForecastRequest.MlSalesRecordDto> mlSales = salesRecords.stream().map(sr -> {
            MlForecastRequest.MlSalesRecordDto dto = new MlForecastRequest.MlSalesRecordDto();
            dto.setProductCode(sr.getProduct().getProductCode());
            dto.setSaleDate(sr.getSaleDate().toString());
            dto.setQuantitySold(sr.getQuantitySold());
            dto.setUnitPrice(sr.getUnitPrice().doubleValue());
            dto.setRevenue(sr.getRevenue().doubleValue());
            return dto;
        }).toList();

        return new MlForecastRequest(datasetId, List.of(7, 30), mlProducts, mlSales);
    }

    private String truncate(String text, int maxLen) {
        if (text == null) return "";
        return text.length() <= maxLen ? text : text.substring(0, maxLen);
    }
}
