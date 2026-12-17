package com.intellistock.controller;

import com.intellistock.client.MlServiceClient;
import com.intellistock.dto.DatasetForecastResponse;
import com.intellistock.service.ForecastService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST endpoints coordinating ML analysis and retrieving persisted demand forecasts.
 */
@RestController
@RequestMapping("/api")
public class ForecastController {

    private final ForecastService forecastService;
    private final MlServiceClient mlServiceClient;

    public ForecastController(ForecastService forecastService, MlServiceClient mlServiceClient) {
        this.forecastService = forecastService;
        this.mlServiceClient = mlServiceClient;
    }

    @PostMapping("/datasets/{id}/analyze")
    public ResponseEntity<DatasetForecastResponse> analyzeDataset(@PathVariable Long id) {
        return ResponseEntity.ok(forecastService.analyzeAndForecastDataset(id));
    }

    @GetMapping("/forecast/{datasetId}")
    public ResponseEntity<DatasetForecastResponse> getForecast(
        @PathVariable Long datasetId,
        @RequestParam(required = false) Integer horizon
    ) {
        return ResponseEntity.ok(forecastService.getDatasetForecasts(datasetId, horizon));
    }

    @GetMapping("/health/ml")
    public ResponseEntity<Map<String, Object>> checkMlHealth() {
        return ResponseEntity.ok(mlServiceClient.checkHealth());
    }
}
