package com.intellistock.dto;

import java.util.List;

/**
 * Aggregated restocking plan response for a dataset.
 */
public class DatasetRestockResponse {

    private Long datasetId;
    private String datasetName;
    private boolean available;
    private int totalProducts;
    private int criticalCount;
    private int reorderRequiredCount;
    private int lowStockCount;
    private int healthyStockCount;
    private long totalUnitsToOrder;
    private List<RestockRecommendationDto> recommendations;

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

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public int getTotalProducts() {
        return totalProducts;
    }

    public void setTotalProducts(int totalProducts) {
        this.totalProducts = totalProducts;
    }

    public int getCriticalCount() {
        return criticalCount;
    }

    public void setCriticalCount(int criticalCount) {
        this.criticalCount = criticalCount;
    }

    public int getReorderRequiredCount() {
        return reorderRequiredCount;
    }

    public void setReorderRequiredCount(int reorderRequiredCount) {
        this.reorderRequiredCount = reorderRequiredCount;
    }

    public int getLowStockCount() {
        return lowStockCount;
    }

    public void setLowStockCount(int lowStockCount) {
        this.lowStockCount = lowStockCount;
    }

    public int getHealthyStockCount() {
        return healthyStockCount;
    }

    public void setHealthyStockCount(int healthyStockCount) {
        this.healthyStockCount = healthyStockCount;
    }

    public long getTotalUnitsToOrder() {
        return totalUnitsToOrder;
    }

    public void setTotalUnitsToOrder(long totalUnitsToOrder) {
        this.totalUnitsToOrder = totalUnitsToOrder;
    }

    public List<RestockRecommendationDto> getRecommendations() {
        return recommendations;
    }

    public void setRecommendations(List<RestockRecommendationDto> recommendations) {
        this.recommendations = recommendations;
    }
}
