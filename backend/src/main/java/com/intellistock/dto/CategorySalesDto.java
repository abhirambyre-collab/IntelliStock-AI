package com.intellistock.dto;

import java.math.BigDecimal;

/**
 * Aggregated sales and revenue metrics for a single product category.
 */
public class CategorySalesDto {

    private String category;
    private long totalQuantity;
    private BigDecimal totalRevenue;
    private long productCount;
    private double revenueSharePercent;

    public CategorySalesDto() {
    }

    public CategorySalesDto(
        String category,
        long totalQuantity,
        BigDecimal totalRevenue,
        long productCount,
        double revenueSharePercent
    ) {
        this.category = category;
        this.totalQuantity = totalQuantity;
        this.totalRevenue = totalRevenue;
        this.productCount = productCount;
        this.revenueSharePercent = revenueSharePercent;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public long getTotalQuantity() {
        return totalQuantity;
    }

    public void setTotalQuantity(long totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    public BigDecimal getTotalRevenue() {
        return totalRevenue;
    }

    public void setTotalRevenue(BigDecimal totalRevenue) {
        this.totalRevenue = totalRevenue;
    }

    public long getProductCount() {
        return productCount;
    }

    public void setProductCount(long productCount) {
        this.productCount = productCount;
    }

    public double getRevenueSharePercent() {
        return revenueSharePercent;
    }

    public void setRevenueSharePercent(double revenueSharePercent) {
        this.revenueSharePercent = revenueSharePercent;
    }
}
