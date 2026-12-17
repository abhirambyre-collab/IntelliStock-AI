package com.intellistock.controller;

import com.intellistock.dto.*;
import com.intellistock.service.DatasetProcessingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST endpoints for Phase 5 dataset processing, status checks,
 * processing summaries, stored products/sales records, and processing history.
 */
@RestController
@RequestMapping("/api/datasets/{id}")
public class DatasetProcessingController {

    private final DatasetProcessingService processingService;

    public DatasetProcessingController(DatasetProcessingService processingService) {
        this.processingService = processingService;
    }

    @PostMapping("/process")
    public ResponseEntity<ProcessingSummaryResponse> processDataset(@PathVariable Long id) {
        return ResponseEntity.ok(processingService.processDataset(id));
    }

    @GetMapping("/processing-status")
    public ResponseEntity<ProcessingStatusResponse> getProcessingStatus(@PathVariable Long id) {
        return ResponseEntity.ok(processingService.getProcessingStatus(id));
    }

    @GetMapping("/processing-summary")
    public ResponseEntity<ProcessingSummaryResponse> getProcessingSummary(@PathVariable Long id) {
        return ResponseEntity.ok(processingService.getProcessingSummary(id));
    }

    @GetMapping("/products")
    public ResponseEntity<List<ProductResponse>> getProcessedProducts(@PathVariable Long id) {
        return ResponseEntity.ok(processingService.getProcessedProducts(id));
    }

    @GetMapping("/sales")
    public ResponseEntity<PagedSalesResponse> getProcessedSales(
        @PathVariable Long id,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "25") int size,
        @RequestParam(required = false) Long productId
    ) {
        return ResponseEntity.ok(processingService.getProcessedSalesRecords(id, page, size, productId));
    }

    @GetMapping("/processing-history")
    public ResponseEntity<List<ProcessingHistoryResponse>> getProcessingHistory(@PathVariable Long id) {
        return ResponseEntity.ok(processingService.getProcessingHistory(id));
    }
}
