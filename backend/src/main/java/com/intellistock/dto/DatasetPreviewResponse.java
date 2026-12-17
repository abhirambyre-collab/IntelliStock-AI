package com.intellistock.dto;

import java.util.List;
import java.util.Map;

/**
 * Response payload for dataset upload and dataset preview endpoints.
 */
public class DatasetPreviewResponse {

    private DatasetResponse dataset;
    private Map<String, String> columnMapping;
    private List<String> validationWarnings;
    private List<ParsedSalesRow> previewRows;

    public DatasetPreviewResponse() {
    }

    public DatasetPreviewResponse(
        DatasetResponse dataset,
        Map<String, String> columnMapping,
        List<String> validationWarnings,
        List<ParsedSalesRow> previewRows
    ) {
        this.dataset = dataset;
        this.columnMapping = columnMapping;
        this.validationWarnings = validationWarnings;
        this.previewRows = previewRows;
    }

    public DatasetResponse getDataset() {
        return dataset;
    }

    public void setDataset(DatasetResponse dataset) {
        this.dataset = dataset;
    }

    public Map<String, String> getColumnMapping() {
        return columnMapping;
    }

    public void setColumnMapping(Map<String, String> columnMapping) {
        this.columnMapping = columnMapping;
    }

    public List<String> getValidationWarnings() {
        return validationWarnings;
    }

    public void setValidationWarnings(List<String> validationWarnings) {
        this.validationWarnings = validationWarnings;
    }

    public List<ParsedSalesRow> getPreviewRows() {
        return previewRows;
    }

    public void setPreviewRows(List<ParsedSalesRow> previewRows) {
        this.previewRows = previewRows;
    }
}
