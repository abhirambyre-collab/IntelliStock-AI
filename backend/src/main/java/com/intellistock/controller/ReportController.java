package com.intellistock.controller;

import com.intellistock.dto.ReportSummaryResponse;
import com.intellistock.service.ReportExportService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;

/**
 * REST endpoints for viewing dataset analysis summaries and downloading
 * CSV or Excel (.xlsx) reports.
 */
@RestController
@RequestMapping("/api/reports/{datasetId}")
public class ReportController {

    private final ReportExportService reportExportService;

    public ReportController(ReportExportService reportExportService) {
        this.reportExportService = reportExportService;
    }

    /**
     * Returns an aggregated analysis summary across sales, forecasts, restocking, and anomalies.
     */
    @GetMapping("/summary")
    public ResponseEntity<ReportSummaryResponse> getReportSummary(@PathVariable Long datasetId) {
        return ResponseEntity.ok(reportExportService.getReportSummary(datasetId));
    }

    /**
     * Exports a dataset report as CSV or Excel (.xlsx).
     * Supported types: summary, forecast, restock, anomalies, full.
     * Supported formats: csv, xlsx (or excel).
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportReport(
        @PathVariable Long datasetId,
        @RequestParam(defaultValue = "full") String type,
        @RequestParam(defaultValue = "xlsx") String format
    ) {
        ReportExportService.ExportedReport exported = reportExportService.exportReport(datasetId, type, format);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(exported.getMediaType());
        headers.setContentDisposition(
            ContentDisposition.attachment()
                .filename(exported.getFilename(), StandardCharsets.UTF_8)
                .build()
        );
        headers.setContentLength(exported.getContent().length);

        return ResponseEntity.ok()
            .headers(headers)
            .body(exported.getContent());
    }
}
