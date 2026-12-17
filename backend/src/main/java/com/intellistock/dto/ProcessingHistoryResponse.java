package com.intellistock.dto;

import com.intellistock.entity.DatasetProcessingHistory;

import java.time.LocalDateTime;

/**
 * API DTO representing an entry in dataset_processing_history.
 */
public class ProcessingHistoryResponse {

    private Long id;
    private Long datasetId;
    private String status;
    private int totalRecordsProcessed;
    private int storedRecordsCount;
    private int productsStoredCount;
    private int categoriesStoredCount;
    private int rejectedRecordsCount;
    private int duplicateRecordsCount;
    private int skippedRecordsCount;
    private String message;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;

    public ProcessingHistoryResponse() {
    }

    public static ProcessingHistoryResponse fromEntity(DatasetProcessingHistory history) {
        ProcessingHistoryResponse dto = new ProcessingHistoryResponse();
        dto.setId(history.getId());
        dto.setDatasetId(history.getDataset().getId());
        dto.setStatus(history.getStatus());
        dto.setTotalRecordsProcessed(history.getTotalRecordsProcessed());
        dto.setStoredRecordsCount(history.getStoredRecordsCount());
        dto.setProductsStoredCount(history.getProductsStoredCount());
        dto.setCategoriesStoredCount(history.getCategoriesStoredCount());
        dto.setRejectedRecordsCount(history.getRejectedRecordsCount());
        dto.setDuplicateRecordsCount(history.getDuplicateRecordsCount());
        dto.setSkippedRecordsCount(history.getSkippedRecordsCount());
        dto.setMessage(history.getMessage());
        dto.setStartedAt(history.getStartedAt());
        dto.setCompletedAt(history.getCompletedAt());
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getDatasetId() {
        return datasetId;
    }

    public void setDatasetId(Long datasetId) {
        this.datasetId = datasetId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getTotalRecordsProcessed() {
        return totalRecordsProcessed;
    }

    public void setTotalRecordsProcessed(int totalRecordsProcessed) {
        this.totalRecordsProcessed = totalRecordsProcessed;
    }

    public int getStoredRecordsCount() {
        return storedRecordsCount;
    }

    public void setStoredRecordsCount(int storedRecordsCount) {
        this.storedRecordsCount = storedRecordsCount;
    }

    public int getProductsStoredCount() {
        return productsStoredCount;
    }

    public void setProductsStoredCount(int productsStoredCount) {
        this.productsStoredCount = productsStoredCount;
    }

    public int getCategoriesStoredCount() {
        return categoriesStoredCount;
    }

    public void setCategoriesStoredCount(int categoriesStoredCount) {
        this.categoriesStoredCount = categoriesStoredCount;
    }

    public int getRejectedRecordsCount() {
        return rejectedRecordsCount;
    }

    public void setRejectedRecordsCount(int rejectedRecordsCount) {
        this.rejectedRecordsCount = rejectedRecordsCount;
    }

    public int getDuplicateRecordsCount() {
        return duplicateRecordsCount;
    }

    public void setDuplicateRecordsCount(int duplicateRecordsCount) {
        this.duplicateRecordsCount = duplicateRecordsCount;
    }

    public int getSkippedRecordsCount() {
        return skippedRecordsCount;
    }

    public void setSkippedRecordsCount(int skippedRecordsCount) {
        this.skippedRecordsCount = skippedRecordsCount;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }
}
