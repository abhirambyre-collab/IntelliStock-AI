package com.intellistock.controller;

import com.intellistock.dto.DatasetPreviewResponse;
import com.intellistock.dto.DatasetResponse;
import com.intellistock.service.DatasetService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * REST endpoints for uploading, validating, listing, previewing, and deleting datasets.
 */
@RestController
@RequestMapping("/api/datasets")
public class DatasetController {

    private final DatasetService datasetService;

    public DatasetController(DatasetService datasetService) {
        this.datasetService = datasetService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DatasetPreviewResponse> uploadDataset(
        @RequestParam("file") MultipartFile file,
        @RequestParam(value = "datasetName", required = false) String datasetName
    ) {
        DatasetPreviewResponse response = datasetService.uploadAndValidate(file, datasetName);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<DatasetResponse>> listDatasets() {
        return ResponseEntity.ok(datasetService.listDatasets());
    }

    @GetMapping("/{id}")
    public ResponseEntity<DatasetResponse> getDataset(@PathVariable Long id) {
        return ResponseEntity.ok(datasetService.getDataset(id));
    }

    @GetMapping("/{id}/preview")
    public ResponseEntity<DatasetPreviewResponse> previewDataset(@PathVariable Long id) {
        return ResponseEntity.ok(datasetService.getDatasetPreview(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteDataset(@PathVariable Long id) {
        datasetService.deleteDataset(id);
        return ResponseEntity.ok(Map.of("message", "Dataset #" + id + " deleted successfully."));
    }
}
