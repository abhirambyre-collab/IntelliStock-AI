package com.intellistock.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Stores explainable inventory replenishment recommendations per product.
 */
@Entity
@Table(
    name = "restock_recommendations",
    indexes = {
        @Index(name = "idx_restock_dataset", columnList = "dataset_id")
    }
)
public class RestockRecommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dataset_id", nullable = false)
    private Dataset dataset;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "current_stock", nullable = false)
    private int currentStock;

    @Column(name = "predicted_demand_7d", nullable = false)
    private double predictedDemand7d;

    @Column(name = "predicted_demand_30d", nullable = false)
    private double predictedDemand30d;

    @Column(name = "avg_daily_demand", nullable = false)
    private double avgDailyDemand;

    @Column(name = "supplier_lead_time", nullable = false)
    private int supplierLeadTime;

    @Column(name = "expected_lead_time_demand", nullable = false)
    private double expectedLeadTimeDemand;

    @Column(name = "safety_stock", nullable = false)
    private double safetyStock;

    @Column(name = "reorder_point", nullable = false)
    private double reorderPoint;

    @Column(name = "target_stock_level", nullable = false)
    private double targetStockLevel;

    @Column(name = "recommended_order_qty", nullable = false)
    private int recommendedOrderQty;

    @Column(name = "stock_status", nullable = false, length = 40)
    private String stockStatus;

    @Column(name = "explanation", nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public RestockRecommendation() {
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

    public int getCurrentStock() {
        return currentStock;
    }

    public void setCurrentStock(int currentStock) {
        this.currentStock = currentStock;
    }

    public double getPredictedDemand7d() {
        return predictedDemand7d;
    }

    public void setPredictedDemand7d(double predictedDemand7d) {
        this.predictedDemand7d = predictedDemand7d;
    }

    public double getPredictedDemand30d() {
        return predictedDemand30d;
    }

    public void setPredictedDemand30d(double predictedDemand30d) {
        this.predictedDemand30d = predictedDemand30d;
    }

    public double getAvgDailyDemand() {
        return avgDailyDemand;
    }

    public void setAvgDailyDemand(double avgDailyDemand) {
        this.avgDailyDemand = avgDailyDemand;
    }

    public int getSupplierLeadTime() {
        return supplierLeadTime;
    }

    public void setSupplierLeadTime(int supplierLeadTime) {
        this.supplierLeadTime = supplierLeadTime;
    }

    public double getExpectedLeadTimeDemand() {
        return expectedLeadTimeDemand;
    }

    public void setExpectedLeadTimeDemand(double expectedLeadTimeDemand) {
        this.expectedLeadTimeDemand = expectedLeadTimeDemand;
    }

    public double getSafetyStock() {
        return safetyStock;
    }

    public void setSafetyStock(double safetyStock) {
        this.safetyStock = safetyStock;
    }

    public double getReorderPoint() {
        return reorderPoint;
    }

    public void setReorderPoint(double reorderPoint) {
        this.reorderPoint = reorderPoint;
    }

    public double getTargetStockLevel() {
        return targetStockLevel;
    }

    public void setTargetStockLevel(double targetStockLevel) {
        this.targetStockLevel = targetStockLevel;
    }

    public int getRecommendedOrderQty() {
        return recommendedOrderQty;
    }

    public void setRecommendedOrderQty(int recommendedOrderQty) {
        this.recommendedOrderQty = recommendedOrderQty;
    }

    public String getStockStatus() {
        return stockStatus;
    }

    public void setStockStatus(String stockStatus) {
        this.stockStatus = stockStatus;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
