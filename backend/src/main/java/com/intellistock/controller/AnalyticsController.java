package com.intellistock.controller;

import com.intellistock.dto.AnalyticsSummaryResponse;
import com.intellistock.dto.SalesAnalyticsResponse;
import com.intellistock.service.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for Phase 6 sales analytics and dashboard metrics.
 */
@RestController
@RequestMapping("/api/analytics/{datasetId}")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/summary")
    public ResponseEntity<AnalyticsSummaryResponse> getSummary(@PathVariable Long datasetId) {
        return ResponseEntity.ok(analyticsService.getSummary(datasetId));
    }

    @GetMapping("/sales")
    public ResponseEntity<SalesAnalyticsResponse> getSalesAnalytics(@PathVariable Long datasetId) {
        return ResponseEntity.ok(analyticsService.getSalesAnalytics(datasetId));
    }
}
