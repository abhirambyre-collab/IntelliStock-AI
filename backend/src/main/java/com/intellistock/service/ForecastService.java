package com.intellistock.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.intellistock.client.MlServiceClient;
import com.intellistock.dto.*;
import com.intellistock.entity.*;
import com.intellistock.exception.BadRequestException;
import com.intellistock.repository.DatasetRepository;
import com.intellistock.repository.ForecastResultRepository;
import com.intellistock.repository.ProductRepository;
import com.intellistock.repository.SalesRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Coordinates Spring Boot <-> Python FastAPI demand forecasting and persists
 * 7-day and 30-day ForecastResult records in MySQL.
 */
@Service
public class ForecastService {

    private final DatasetService datasetService;
    private final DatasetProcessingService processingService;
    private final RestockService restockService;
    private final AnomalyService anomalyService;
    private final DatasetRepository datasetRepository;
    private final ProductRepository productRepository;
    private final SalesRecordRepository salesRecordRepository;
    private final ForecastResultRepository forecastResultRepository;
    private final MlServiceClient mlServiceClient;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public ForecastService(
        DatasetService datasetService,
        DatasetProcessingService processingService,
        RestockService restockService,
        AnomalyService anomalyService,
        DatasetRepository datasetRepository,
        ProductRepository productRepository,
        SalesRecordRepository salesRecordRepository,
        ForecastResultRepository forecastResultRepository,
        MlServiceClient mlServiceClient,
        ObjectMapper objectMapper,
        TransactionTemplate transactionTemplate
    ) {
        this.datasetService = datasetService;
        this.processingService = processingService;
        this.restockService = restockService;
        this.anomalyService = anomalyService;
        this.datasetRepository = datasetRepository;
        this.productRepository = productRepository;
        this.salesRecordRepository = salesRecordRepository;
        this.forecastResultRepository = forecastResultRepository;
        this.mlServiceClient = mlServiceClient;
        this.objectMapper = objectMapper;
        this.transactionTemplate = transactionTemplate;
    }

    /**
     * Triggers full ML demand forecasting for a dataset via Python FastAPI
     * and stores 7-day and 30-day predictions in MySQL.
     */
    public DatasetForecastResponse analyzeAndForecastDataset(Long datasetId) {
        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);

        // Ensure dataset is processed into products & sales_records first
        if (dataset.getStatus() == DatasetStatus.UPLOADED || salesRecordRepository.countByDatasetId(datasetId) == 0) {
            processingService.processDataset(datasetId);
            dataset = datasetService.findDatasetOrThrow(datasetId);
        }

        List<Product> products = productRepository.findByDatasetIdOrderByProductNameAsc(datasetId);
        List<SalesRecord> salesRecords = salesRecordRepository.findWithProductByDatasetIdOrderBySaleDateAsc(datasetId);

        if (products.isEmpty() || salesRecords.isEmpty()) {
            throw new BadRequestException("Dataset #" + datasetId + " has no processed sales records to forecast.");
        }

        MlForecastRequest mlRequest = buildMlRequest(datasetId, products, salesRecords);
        MlForecastResponse mlResponse = mlServiceClient.requestForecasts(mlRequest);

        Map<String, Product> productByCode = new HashMap<>();
        for (Product p : products) {
            productByCode.put(p.getProductCode(), p);
        }

        transactionTemplate.executeWithoutResult(status -> {
            forecastResultRepository.deleteByDatasetId(datasetId);

            Dataset managedDataset = datasetService.findDatasetOrThrow(datasetId);
            List<ForecastResult> entitiesToSave = new ArrayList<>();

            for (MlForecastResponse.ProductForecast pf : mlResponse.getForecasts()) {
                Product product = productByCode.get(pf.getProductCode());
                if (product == null || pf.getHorizons() == null) {
                    continue;
                }
                for (MlForecastResponse.HorizonForecast horizon : pf.getHorizons()) {
                    ForecastResult entity = new ForecastResult();
                    entity.setDataset(managedDataset);
                    entity.setProduct(product);
                    entity.setHorizonDays(horizon.getHorizonDays());
                    entity.setPredictedTotalDemand(horizon.getPredictedTotalDemand());
                    entity.setPredictedDailyAvg(horizon.getPredictedDailyAvg());
                    entity.setModelUsed(pf.getModelUsed());
                    entity.setMae(pf.getMae());
                    entity.setRmse(pf.getRmse());
                    entity.setReliabilityNote(truncate(pf.getReliabilityNote(), 500));
                    entity.setDailyPredictionsJson(serializeDailyPredictions(horizon.getDailyPredictions()));
                    entitiesToSave.add(entity);
                }
            }

            forecastResultRepository.saveAll(entitiesToSave);

            managedDataset.setStatus(DatasetStatus.ANALYZED);
            managedDataset.setAnalyzedAt(LocalDateTime.now());
            datasetRepository.save(managedDataset);
        });

        // Also compute and persist smart restocking recommendations (reusing forecasts) and sales anomalies
        restockService.generateAndSaveRestockRecommendations(datasetId, mlResponse.getForecasts());
        anomalyService.detectAndSaveAnomalies(datasetId);

        return getDatasetForecasts(datasetId, null);
    }

    /**
     * Reads stored forecasts from MySQL and joins aggregated historical daily sales
     * for Chart.js visualization.
     */
    @Transactional(readOnly = true)
    public DatasetForecastResponse getDatasetForecasts(Long datasetId, Integer horizonFilter) {
        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);
        List<ForecastResult> stored = forecastResultRepository.findByDatasetIdOrderByProductProductNameAscHorizonDaysAsc(datasetId);

        DatasetForecastResponse response = new DatasetForecastResponse();
        response.setDatasetId(dataset.getId());
        response.setDatasetName(dataset.getDatasetName());
        response.setDatasetStatus(dataset.getStatus());
        response.setAnalyzedAt(dataset.getAnalyzedAt());

        if (stored.isEmpty()) {
            response.setAnalyzed(false);
            response.setProductCount(0);
            response.setForecasts(Collections.emptyList());
            return response;
        }

        // Build daily historical series per product from persisted sales_records
        List<SalesRecord> salesRecords = salesRecordRepository.findWithProductByDatasetIdOrderBySaleDateAsc(datasetId);
        Map<Long, Map<LocalDate, Double>> historyByProduct = new HashMap<>();
        for (SalesRecord sr : salesRecords) {
            Long prodId = sr.getProduct().getId();
            historyByProduct
                .computeIfAbsent(prodId, k -> new TreeMap<>())
                .merge(sr.getSaleDate(), (double) sr.getQuantitySold(), Double::sum);
        }

        Set<Long> uniqueProducts = new HashSet<>();
        List<ForecastViewDto> views = new ArrayList<>();

        for (ForecastResult fr : stored) {
            uniqueProducts.add(fr.getProduct().getId());
            if (horizonFilter != null && fr.getHorizonDays() != horizonFilter) {
                continue;
            }

            ForecastViewDto view = new ForecastViewDto();
            Product product = fr.getProduct();
            view.setProductId(product.getId());
            view.setProductCode(product.getProductCode());
            view.setProductName(product.getProductName());
            view.setCategory(product.getCategory());
            view.setHorizonDays(fr.getHorizonDays());
            view.setPredictedTotalDemand(fr.getPredictedTotalDemand());
            view.setPredictedDailyAvg(fr.getPredictedDailyAvg());
            view.setModelUsed(fr.getModelUsed());
            view.setMae(fr.getMae());
            view.setRmse(fr.getRmse());
            view.setReliabilityNote(fr.getReliabilityNote());
            view.setDailyPredictions(deserializeDailyPredictions(fr.getDailyPredictionsJson()));

            Map<LocalDate, Double> prodHistory = historyByProduct.getOrDefault(product.getId(), Collections.emptyMap());
            List<MlForecastResponse.HistoricalPoint> histList = new ArrayList<>(prodHistory.size());
            for (Map.Entry<LocalDate, Double> entry : prodHistory.entrySet()) {
                MlForecastResponse.HistoricalPoint hp = new MlForecastResponse.HistoricalPoint();
                hp.setDate(entry.getKey().toString());
                hp.setActualQty(entry.getValue());
                histList.add(hp);
            }
            view.setHistoricalSeries(histList);
            views.add(view);
        }

        response.setAnalyzed(true);
        response.setProductCount(uniqueProducts.size());
        response.setForecasts(views);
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

    private String serializeDailyPredictions(List<MlForecastResponse.DailyPrediction> predictions) {
        try {
            return objectMapper.writeValueAsString(predictions != null ? predictions : Collections.emptyList());
        } catch (Exception ex) {
            return "[]";
        }
    }

    private List<MlForecastResponse.DailyPrediction> deserializeDailyPredictions(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private String truncate(String text, int maxLen) {
        if (text == null) return null;
        return text.length() <= maxLen ? text : text.substring(0, maxLen);
    }
}
