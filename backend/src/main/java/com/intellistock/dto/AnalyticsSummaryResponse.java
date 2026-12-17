package com.intellistock.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * High-level KPI summary calculated from persisted sales records of a dataset.
 */
public class AnalyticsSummaryResponse {

    private Long datasetId;
    private String datasetName;
    private boolean processed;
    private BigDecimal totalRevenue;
    private long totalQuantitySold;
    private long totalProducts;
    private long activeDays;
    private BigDecimal avgDailyRevenue;
    private double avgDailyQuantity;
    private long productsRequiringRestock;
    private LocalDate startDate;
    private LocalDate endDate;

    public AnalyticsSummaryResponse() {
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

    public boolean isProcessed() {
        return processed;
    }

    public void setProcessed(boolean processed) {
        this.processed = processed;
    }

    public BigDecimal getTotalRevenue() {
        return totalRevenue;
    }

    public void setTotalRevenue(BigDecimal totalRevenue) {
        this.totalRevenue = totalRevenue;
    }

    public long getTotalQuantitySold() {
        return totalQuantitySold;
    }

    public void setTotalQuantitySold(long totalQuantitySold) {
        this.totalQuantitySold = totalQuantitySold;
    }

    public long getTotalProducts() {
        return totalProducts;
    }

    public void setTotalProducts(long totalProducts) {
        this.totalProducts = totalProducts;
    }

    public long getActiveDays() {
        return activeDays;
    }

    public void setActiveDays(long activeDays) {
        this.activeDays = activeDays;
    }

    public BigDecimal getAvgDailyRevenue() {
        return avgDailyRevenue;
    }

    public void setAvgDailyRevenue(BigDecimal avgDailyRevenue) {
        this.avgDailyRevenue = avgDailyRevenue;
    }

    public double getAvgDailyQuantity() {
        return avgDailyQuantity;
    }

    public void setAvgDailyQuantity(double avgDailyQuantity) {
        this.avgDailyQuantity = avgDailyQuantity;
    }

    public long getProductsRequiringRestock() {
        return productsRequiringRestock;
    }

    public void setProductsRequiringRestock(long productsRequiringRestock) {
        this.productsRequiringRestock = productsRequiringRestock;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }
}
