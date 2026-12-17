package com.intellistock.dto;

import com.intellistock.entity.DatasetStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Aggregated analysis summary for a dataset used on the Reports & Export page
 * and inside exported Executive Summary reports.
 */
public class ReportSummaryResponse {

    private Long datasetId;
    private String datasetName;
    private String originalFilename;
    private DatasetStatus datasetStatus;
    private LocalDateTime uploadedAt;
    private LocalDateTime processedAt;
    private LocalDateTime analyzedAt;

    private int totalRows;
    private int validRows;
    private int duplicateRowsSkipped;
    private int invalidRowsSkipped;

    private boolean analyticsAvailable;
    private BigDecimal totalRevenue;
    private long totalQuantitySold;
    private long totalProducts;
    private long activeDays;
    private BigDecimal avgDailyRevenue;
    private double avgDailyQuantity;
    private LocalDate startDate;
    private LocalDate endDate;
    private List<CategorySalesDto> categoryBreakdown;
    private List<ProductSalesSummaryDto> bestSellingProducts;
    private List<ProductSalesSummaryDto> lowestSellingProducts;

    private boolean forecastAvailable;
    private int forecastProductCount;
    private int randomForestCount;
    private int movingAverageCount;
    private double totalPredictedDemand7d;
    private double totalPredictedDemand30d;
    private Double avgMae;
    private Double avgRmse;

    private boolean restockAvailable;
    private int criticalCount;
    private int reorderRequiredCount;
    private int lowStockCount;
    private int healthyStockCount;
    private long totalUnitsToOrder;

    private boolean anomaliesAvailable;
    private int totalAnomalies;
    private int spikeCount;
    private int dropCount;
    private int otherAnomalyCount;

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

    public String getOriginalFilename() {
        return originalFilename;
    }

    public void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    public DatasetStatus getDatasetStatus() {
        return datasetStatus;
    }

    public void setDatasetStatus(DatasetStatus datasetStatus) {
        this.datasetStatus = datasetStatus;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    public void setUploadedAt(LocalDateTime uploadedAt) {
        this.uploadedAt = uploadedAt;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }

    public LocalDateTime getAnalyzedAt() {
        return analyzedAt;
    }

    public void setAnalyzedAt(LocalDateTime analyzedAt) {
        this.analyzedAt = analyzedAt;
    }

    public int getTotalRows() {
        return totalRows;
    }

    public void setTotalRows(int totalRows) {
        this.totalRows = totalRows;
    }

    public int getValidRows() {
        return validRows;
    }

    public void setValidRows(int validRows) {
        this.validRows = validRows;
    }

    public int getDuplicateRowsSkipped() {
        return duplicateRowsSkipped;
    }

    public void setDuplicateRowsSkipped(int duplicateRowsSkipped) {
        this.duplicateRowsSkipped = duplicateRowsSkipped;
    }

    public int getInvalidRowsSkipped() {
        return invalidRowsSkipped;
    }

    public void setInvalidRowsSkipped(int invalidRowsSkipped) {
        this.invalidRowsSkipped = invalidRowsSkipped;
    }

    public boolean isAnalyticsAvailable() {
        return analyticsAvailable;
    }

    public void setAnalyticsAvailable(boolean analyticsAvailable) {
        this.analyticsAvailable = analyticsAvailable;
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

    public List<CategorySalesDto> getCategoryBreakdown() {
        return categoryBreakdown;
    }

    public void setCategoryBreakdown(List<CategorySalesDto> categoryBreakdown) {
        this.categoryBreakdown = categoryBreakdown;
    }

    public List<ProductSalesSummaryDto> getBestSellingProducts() {
        return bestSellingProducts;
    }

    public void setBestSellingProducts(List<ProductSalesSummaryDto> bestSellingProducts) {
        this.bestSellingProducts = bestSellingProducts;
    }

    public List<ProductSalesSummaryDto> getLowestSellingProducts() {
        return lowestSellingProducts;
    }

    public void setLowestSellingProducts(List<ProductSalesSummaryDto> lowestSellingProducts) {
        this.lowestSellingProducts = lowestSellingProducts;
    }

    public boolean isForecastAvailable() {
        return forecastAvailable;
    }

    public void setForecastAvailable(boolean forecastAvailable) {
        this.forecastAvailable = forecastAvailable;
    }

    public int getForecastProductCount() {
        return forecastProductCount;
    }

    public void setForecastProductCount(int forecastProductCount) {
        this.forecastProductCount = forecastProductCount;
    }

    public int getRandomForestCount() {
        return randomForestCount;
    }

    public void setRandomForestCount(int randomForestCount) {
        this.randomForestCount = randomForestCount;
    }

    public int getMovingAverageCount() {
        return movingAverageCount;
    }

    public void setMovingAverageCount(int movingAverageCount) {
        this.movingAverageCount = movingAverageCount;
    }

    public double getTotalPredictedDemand7d() {
        return totalPredictedDemand7d;
    }

    public void setTotalPredictedDemand7d(double totalPredictedDemand7d) {
        this.totalPredictedDemand7d = totalPredictedDemand7d;
    }

    public double getTotalPredictedDemand30d() {
        return totalPredictedDemand30d;
    }

    public void setTotalPredictedDemand30d(double totalPredictedDemand30d) {
        this.totalPredictedDemand30d = totalPredictedDemand30d;
    }

    public Double getAvgMae() {
        return avgMae;
    }

    public void setAvgMae(Double avgMae) {
        this.avgMae = avgMae;
    }

    public Double getAvgRmse() {
        return avgRmse;
    }

    public void setAvgRmse(Double avgRmse) {
        this.avgRmse = avgRmse;
    }

    public boolean isRestockAvailable() {
        return restockAvailable;
    }

    public void setRestockAvailable(boolean restockAvailable) {
        this.restockAvailable = restockAvailable;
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

    public boolean isAnomaliesAvailable() {
        return anomaliesAvailable;
    }

    public void setAnomaliesAvailable(boolean anomaliesAvailable) {
        this.anomaliesAvailable = anomaliesAvailable;
    }

    public int getTotalAnomalies() {
        return totalAnomalies;
    }

    public void setTotalAnomalies(int totalAnomalies) {
        this.totalAnomalies = totalAnomalies;
    }

    public int getSpikeCount() {
        return spikeCount;
    }

    public void setSpikeCount(int spikeCount) {
        this.spikeCount = spikeCount;
    }

    public int getDropCount() {
        return dropCount;
    }

    public void setDropCount(int dropCount) {
        this.dropCount = dropCount;
    }

    public int getOtherAnomalyCount() {
        return otherAnomalyCount;
    }

    public void setOtherAnomalyCount(int otherAnomalyCount) {
        this.otherAnomalyCount = otherAnomalyCount;
    }
}
