package com.intellistock.dto;

import com.intellistock.entity.DatasetStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Detailed summary returned after processing and storing a dataset in MySQL.
 */
public class ProcessingSummaryResponse {

    private Long datasetId;
    private String datasetName;
    private DatasetStatus datasetStatus;
    private String processingStatus;
    private int totalRecordsProcessed;
    private int storedSalesRecords;
    private int productsStored;
    private int categoriesStored;
    private int rejectedRecords;
    private int duplicateRecords;
    private int skippedRecords;
    private String message;
    private List<String> cleaningNotes;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;

    public ProcessingSummaryResponse() {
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

    public String getProcessingStatus() {
        return processingStatus;
    }

    public void setProcessingStatus(String processingStatus) {
        this.processingStatus = processingStatus;
    }

    public int getTotalRecordsProcessed() {
        return totalRecordsProcessed;
    }

    public void setTotalRecordsProcessed(int totalRecordsProcessed) {
        this.totalRecordsProcessed = totalRecordsProcessed;
    }

    public int getStoredSalesRecords() {
        return storedSalesRecords;
    }

    public void setStoredSalesRecords(int storedSalesRecords) {
        this.storedSalesRecords = storedSalesRecords;
    }

    public int getProductsStored() {
        return productsStored;
    }

    public void setProductsStored(int productsStored) {
        this.productsStored = productsStored;
    }

    public int getCategoriesStored() {
        return categoriesStored;
    }

    public void setCategoriesStored(int categoriesStored) {
        this.categoriesStored = categoriesStored;
    }

    public int getRejectedRecords() {
        return rejectedRecords;
    }

    public void setRejectedRecords(int rejectedRecords) {
        this.rejectedRecords = rejectedRecords;
    }

    public int getDuplicateRecords() {
        return duplicateRecords;
    }

    public void setDuplicateRecords(int duplicateRecords) {
        this.duplicateRecords = duplicateRecords;
    }

    public int getSkippedRecords() {
        return skippedRecords;
    }

    public void setSkippedRecords(int skippedRecords) {
        this.skippedRecords = skippedRecords;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public List<String> getCleaningNotes() {
        return cleaningNotes;
    }

    public void setCleaningNotes(List<String> cleaningNotes) {
        this.cleaningNotes = cleaningNotes;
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
