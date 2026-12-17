package com.intellistock.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Stores ML demand forecast outputs (7-day or 30-day) for a product in a dataset.
 */
@Entity
@Table(
    name = "forecast_results",
    indexes = {
        @Index(name = "idx_forecast_dataset", columnList = "dataset_id")
    }
)
public class ForecastResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dataset_id", nullable = false)
    private Dataset dataset;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "horizon_days", nullable = false)
    private int horizonDays;

    @Column(name = "predicted_total_demand", nullable = false)
    private double predictedTotalDemand;

    @Column(name = "predicted_daily_avg", nullable = false)
    private double predictedDailyAvg;

    @Column(name = "model_used", nullable = false, length = 100)
    private String modelUsed;

    @Column(name = "mae")
    private Double mae;

    @Column(name = "rmse")
    private Double rmse;

    @Column(name = "daily_predictions_json", columnDefinition = "LONGTEXT")
    private String dailyPredictionsJson;

    @Column(name = "reliability_note", length = 500)
    private String reliabilityNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public ForecastResult() {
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

    public int getHorizonDays() {
        return horizonDays;
    }

    public void setHorizonDays(int horizonDays) {
        this.horizonDays = horizonDays;
    }

    public double getPredictedTotalDemand() {
        return predictedTotalDemand;
    }

    public void setPredictedTotalDemand(double predictedTotalDemand) {
        this.predictedTotalDemand = predictedTotalDemand;
    }

    public double getPredictedDailyAvg() {
        return predictedDailyAvg;
    }

    public void setPredictedDailyAvg(double predictedDailyAvg) {
        this.predictedDailyAvg = predictedDailyAvg;
    }

    public String getModelUsed() {
        return modelUsed;
    }

    public void setModelUsed(String modelUsed) {
        this.modelUsed = modelUsed;
    }

    public Double getMae() {
        return mae;
    }

    public void setMae(Double mae) {
        this.mae = mae;
    }

    public Double getRmse() {
        return rmse;
    }

    public void setRmse(Double rmse) {
        this.rmse = rmse;
    }

    public String getDailyPredictionsJson() {
        return dailyPredictionsJson;
    }

    public void setDailyPredictionsJson(String dailyPredictionsJson) {
        this.dailyPredictionsJson = dailyPredictionsJson;
    }

    public String getReliabilityNote() {
        return reliabilityNote;
    }

    public void setReliabilityNote(String reliabilityNote) {
        this.reliabilityNote = reliabilityNote;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
