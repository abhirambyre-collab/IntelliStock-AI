package com.intellistock.controller;

import com.intellistock.dto.DatasetAnomaliesResponse;
import com.intellistock.service.AnomalyService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST endpoints for retrieving and triggering sales anomaly detection.
 */
@RestController
@RequestMapping("/api/anomalies/{datasetId}")
public class AnomalyController {

    private final AnomalyService anomalyService;

    public AnomalyController(AnomalyService anomalyService) {
        this.anomalyService = anomalyService;
    }

    @GetMapping
    public ResponseEntity<DatasetAnomaliesResponse> getAnomalies(
        @PathVariable Long datasetId,
        @RequestParam(required = false) String type
    ) {
        return ResponseEntity.ok(anomalyService.getAnomalies(datasetId, type));
    }

    @PostMapping("/detect")
    public ResponseEntity<DatasetAnomaliesResponse> detectAnomalies(@PathVariable Long datasetId) {
        return ResponseEntity.ok(anomalyService.detectAndSaveAnomalies(datasetId));
    }
}
