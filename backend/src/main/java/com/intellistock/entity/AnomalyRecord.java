package com.intellistock.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Stores unusual sales spikes or drops detected in a dataset.
 */
@Entity
@Table(
    name = "anomaly_records",
    indexes = {
        @Index(name = "idx_anomaly_dataset", columnList = "dataset_id")
    }
)
public class AnomalyRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dataset_id", nullable = false)
    private Dataset dataset;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "anomaly_date", nullable = false)
    private LocalDate anomalyDate;

    @Column(name = "actual_quantity", nullable = false)
    private int actualQuantity;

    @Column(name = "expected_quantity", nullable = false)
    private double expectedQuantity;

    @Column(name = "deviation_score", nullable = false)
    private double deviationScore;

    @Column(name = "anomaly_type", nullable = false, length = 40)
    private String anomalyType;

    @Column(name = "detection_method", nullable = false, length = 60)
    private String detectionMethod;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public AnomalyRecord() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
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

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public LocalDate getAnomalyDate() {
        return anomalyDate;
    }

    public void setAnomalyDate(LocalDate anomalyDate) {
        this.anomalyDate = anomalyDate;
    }

    public int getActualQuantity() {
        return actualQuantity;
    }

    public void setActualQuantity(int actualQuantity) {
        this.actualQuantity = actualQuantity;
    }

    public double getExpectedQuantity() {
        return expectedQuantity;
    }

    public void setExpectedQuantity(double expectedQuantity) {
        this.expectedQuantity = expectedQuantity;
    }

    public double getDeviationScore() {
        return deviationScore;
    }

    public void setDeviationScore(double deviationScore) {
        this.deviationScore = deviationScore;
    }

    public String getAnomalyType() {
        return anomalyType;
    }

    public void setAnomalyType(String anomalyType) {
        this.anomalyType = anomalyType;
    }

    public String getDetectionMethod() {
        return detectionMethod;
    }

    public void setDetectionMethod(String detectionMethod) {
        this.detectionMethod = detectionMethod;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
