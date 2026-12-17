package com.intellistock.dto;

import com.intellistock.entity.DatasetStatus;

import java.time.LocalDateTime;

/**
 * Lightweight status response for polling or checking dataset processing state.
 */
public class ProcessingStatusResponse {

    private Long datasetId;
    private String datasetName;
    private DatasetStatus datasetStatus;
    private String latestRunStatus;
    private String message;
    private LocalDateTime processedAt;

    public ProcessingStatusResponse() {
    }

    public ProcessingStatusResponse(
        Long datasetId,
        String datasetName,
        DatasetStatus datasetStatus,
        String latestRunStatus,
        String message,
        LocalDateTime processedAt
    ) {
        this.datasetId = datasetId;
        this.datasetName = datasetName;
        this.datasetStatus = datasetStatus;
        this.latestRunStatus = latestRunStatus;
        this.message = message;
        this.processedAt = processedAt;
    }

    public Long getDatasetId() {
        return datasetId;
    }

    public void setDatasetId(Long datasetId) {
        this.datasetId = datasetId;
    }

    public String getDatasetName() {
        return datasetName;
    }

    public void setDatasetName(String datasetName) {
        this.datasetName = datasetName;
    }

    public DatasetStatus getDatasetStatus() {
        return datasetStatus;
    }

    public void setDatasetStatus(DatasetStatus datasetStatus) {
        this.datasetStatus = datasetStatus;
    }

    public String getLatestRunStatus() {
        return latestRunStatus;
    }

    public void setLatestRunStatus(String latestRunStatus) {
        this.latestRunStatus = latestRunStatus;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }
}
