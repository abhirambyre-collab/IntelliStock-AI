package com.intellistock.dto;

import java.util.List;

/**
 * Full sales analytics response containing KPI summary, daily/weekly/monthly trends,
 * category revenue breakdown, and best/lowest-selling products.
 */
public class SalesAnalyticsResponse {

    private Long datasetId;
    private boolean processed;
    private AnalyticsSummaryResponse summary;
    private List<TrendPointDto> dailyTrends;
    private List<TrendPointDto> weeklyTrends;
    private List<TrendPointDto> monthlyTrends;
    private List<CategorySalesDto> categoryBreakdown;
    private List<ProductSalesSummaryDto> bestSellingProducts;
    private List<ProductSalesSummaryDto> lowestSellingProducts;

    public SalesAnalyticsResponse() {
    }

    public Long getDatasetId() {
        return datasetId;
    }

    public void setDatasetId(Long datasetId) {
        this.datasetId = datasetId;
    }

    public boolean isProcessed() {
        return processed;
    }

    public void setProcessed(boolean processed) {
        this.processed = processed;
    }

    public AnalyticsSummaryResponse getSummary() {
        return summary;
    }

    public void setSummary(AnalyticsSummaryResponse summary) {
        this.summary = summary;
    }

    public List<TrendPointDto> getDailyTrends() {
        return dailyTrends;
    }

    public void setDailyTrends(List<TrendPointDto> dailyTrends) {
        this.dailyTrends = dailyTrends;
    }

    public List<TrendPointDto> getWeeklyTrends() {
        return weeklyTrends;
    }

    public void setWeeklyTrends(List<TrendPointDto> weeklyTrends) {
        this.weeklyTrends = weeklyTrends;
    }

    public List<TrendPointDto> getMonthlyTrends() {
        return monthlyTrends;
    }

    public void setMonthlyTrends(List<TrendPointDto> monthlyTrends) {
        this.monthlyTrends = monthlyTrends;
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
}
