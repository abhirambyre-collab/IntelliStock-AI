package com.intellistock.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Audit trail tracking each dataset processing and cleaning execution.
 */
@Entity
@Table(
    name = "dataset_processing_history",
    indexes = {
        @Index(name = "idx_processing_history_dataset", columnList = "dataset_id, started_at")
    }
)
public class DatasetProcessingHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dataset_id", nullable = false)
    private Dataset dataset;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "total_records_processed", nullable = false)
    private int totalRecordsProcessed = 0;

    @Column(name = "stored_records_count", nullable = false)
    private int storedRecordsCount = 0;

    @Column(name = "products_stored_count", nullable = false)
    private int productsStoredCount = 0;

    @Column(name = "categories_stored_count", nullable = false)
    private int categoriesStoredCount = 0;

    @Column(name = "rejected_records_count", nullable = false)
    private int rejectedRecordsCount = 0;

    @Column(name = "duplicate_records_count", nullable = false)
    private int duplicateRecordsCount = 0;

    @Column(name = "skipped_records_count", nullable = false)
    private int skippedRecordsCount = 0;

    @Column(name = "message", columnDefinition = "TEXT")
    private String message;

    @Column(name = "started_at", nullable = false, updatable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    public DatasetProcessingHistory() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.startedAt == null) {
            this.startedAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Dataset getDataset() {
        return dataset;
    }

    public void setDataset(Dataset dataset) {
        this.dataset = dataset;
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
