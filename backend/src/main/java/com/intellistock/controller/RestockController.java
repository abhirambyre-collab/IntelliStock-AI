package com.intellistock.controller;

import com.intellistock.dto.DatasetRestockResponse;
import com.intellistock.service.RestockService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST endpoints for smart restocking recommendations.
 */
@RestController
@RequestMapping("/api/restock/{datasetId}")
public class RestockController {

    private final RestockService restockService;

    public RestockController(RestockService restockService) {
        this.restockService = restockService;
    }

    @GetMapping
    public ResponseEntity<DatasetRestockResponse> getRestockRecommendations(
        @PathVariable Long datasetId,
        @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok(restockService.getRestockRecommendations(datasetId, status));
    }

    @PostMapping("/generate")
    public ResponseEntity<DatasetRestockResponse> generateRestockRecommendations(@PathVariable Long datasetId) {
        return ResponseEntity.ok(restockService.generateAndSaveRestockRecommendations(datasetId));
    }
}
