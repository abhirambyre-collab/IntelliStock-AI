package com.intellistock.service;

import com.intellistock.client.MlServiceClient;
import com.intellistock.dto.*;
import com.intellistock.entity.*;
import com.intellistock.exception.BadRequestException;
import com.intellistock.repository.ProductRepository;
import com.intellistock.repository.RestockRecommendationRepository;
import com.intellistock.repository.SalesRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;

/**
 * Generates, persists, and retrieves explainable restocking recommendations
 * based on predicted demand, current stock, supplier lead time, and safety stock.
 */
@Service
public class RestockService {

    private final DatasetService datasetService;
    private final DatasetProcessingService processingService;
    private final ProductRepository productRepository;
    private final SalesRecordRepository salesRecordRepository;
    private final RestockRecommendationRepository restockRepository;
    private final MlServiceClient mlServiceClient;
    private final TransactionTemplate transactionTemplate;

    public RestockService(
        DatasetService datasetService,
        DatasetProcessingService processingService,
        ProductRepository productRepository,
        SalesRecordRepository salesRecordRepository,
        RestockRecommendationRepository restockRepository,
        MlServiceClient mlServiceClient,
        TransactionTemplate transactionTemplate
    ) {
        this.datasetService = datasetService;
        this.processingService = processingService;
        this.productRepository = productRepository;
        this.salesRecordRepository = salesRecordRepository;
        this.restockRepository = restockRepository;
        this.mlServiceClient = mlServiceClient;
        this.transactionTemplate = transactionTemplate;
    }

    /**
     * Generates and persists restocking recommendations for a dataset via Python FastAPI.
     */
    public DatasetRestockResponse generateAndSaveRestockRecommendations(Long datasetId) {
        return generateAndSaveRestockRecommendations(datasetId, null);
    }

    public DatasetRestockResponse generateAndSaveRestockRecommendations(
        Long datasetId,
        List<MlForecastResponse.ProductForecast> precomputedForecasts
    ) {
        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);

        if (dataset.getStatus() == DatasetStatus.UPLOADED || salesRecordRepository.countByDatasetId(datasetId) == 0) {
            processingService.processDataset(datasetId);
        }

        List<Product> products = productRepository.findByDatasetIdOrderByProductNameAsc(datasetId);
        List<SalesRecord> salesRecords = salesRecordRepository.findWithProductByDatasetIdOrderBySaleDateAsc(datasetId);

        if (products.isEmpty() || salesRecords.isEmpty()) {
            throw new BadRequestException("Dataset #" + datasetId + " has no processed records for restocking analysis.");
        }

        MlForecastRequest mlRequest = buildMlRequest(datasetId, products, salesRecords);
        if (precomputedForecasts != null && !precomputedForecasts.isEmpty()) {
            mlRequest.setForecasts(precomputedForecasts);
        }
        MlRestockResponse mlResponse = mlServiceClient.requestRestockRecommendations(mlRequest);

        Map<String, Product> productByCode = new HashMap<>();
        for (Product p : products) {
            productByCode.put(p.getProductCode(), p);
        }

        transactionTemplate.executeWithoutResult(status -> {
            restockRepository.deleteByDatasetId(datasetId);
            Dataset managedDataset = datasetService.findDatasetOrThrow(datasetId);

            List<RestockRecommendation> entities = new ArrayList<>();
            for (MlRestockResponse.MlRestockItem item : mlResponse.getRecommendations()) {
                Product product = productByCode.get(item.getProductCode());
                if (product == null) {
                    continue;
                }
                RestockRecommendation rec = new RestockRecommendation();
                rec.setDataset(managedDataset);
                rec.setProduct(product);
                rec.setCurrentStock(item.getCurrentStock());
                rec.setPredictedDemand7d(item.getPredictedDemand7d());
                rec.setPredictedDemand30d(item.getPredictedDemand30d());
                rec.setAvgDailyDemand(item.getAvgDailyDemand());
                rec.setSupplierLeadTime(item.getSupplierLeadTime());
                rec.setExpectedLeadTimeDemand(item.getExpectedLeadTimeDemand());
                rec.setSafetyStock(item.getSafetyStock());
                rec.setReorderPoint(item.getReorderPoint());
                rec.setTargetStockLevel(item.getTargetStockLevel());
                rec.setRecommendedOrderQty(Math.max(0, item.getRecommendedOrderQty()));
                rec.setStockStatus(item.getStockStatus());
                rec.setExplanation(item.getExplanation());
                entities.add(rec);
            }
            restockRepository.saveAll(entities);
        });

        return getRestockRecommendations(datasetId, null);
    }

    @Transactional(readOnly = true)
    public DatasetRestockResponse getRestockRecommendations(Long datasetId, String statusFilter) {
        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);
        List<RestockRecommendation> stored = restockRepository.findByDatasetIdOrderByRecommendedOrderQtyDesc(datasetId);

        DatasetRestockResponse response = new DatasetRestockResponse();
        response.setDatasetId(dataset.getId());
        response.setDatasetName(dataset.getDatasetName());

        if (stored.isEmpty()) {
            response.setAvailable(false);
            response.setRecommendations(Collections.emptyList());
            return response;
        }

        int critical = 0;
        int reorder = 0;
        int low = 0;
        int healthy = 0;
        long totalOrderUnits = 0;

        List<RestockRecommendationDto> filtered = new ArrayList<>();
        for (RestockRecommendation rec : stored) {
            switch (rec.getStockStatus()) {
                case "Critical Stock" -> critical++;
                case "Reorder Required" -> reorder++;
                case "Low Stock" -> low++;
                default -> healthy++;
            }
            totalOrderUnits += rec.getRecommendedOrderQty();

            if (statusFilter == null || statusFilter.isBlank()
                || rec.getStockStatus().equalsIgnoreCase(statusFilter.trim())) {
                filtered.add(RestockRecommendationDto.fromEntity(rec));
            }
        }

        response.setAvailable(true);
        response.setTotalProducts(stored.size());
        response.setCriticalCount(critical);
        response.setReorderRequiredCount(reorder);
        response.setLowStockCount(low);
        response.setHealthyStockCount(healthy);
        response.setTotalUnitsToOrder(totalOrderUnits);
        response.setRecommendations(filtered);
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
}
