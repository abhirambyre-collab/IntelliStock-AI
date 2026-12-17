package com.intellistock.dto;

import java.math.BigDecimal;

/**
 * Represents a single time-bucket point (daily, weekly, or monthly) in a sales trend chart.
 */
public class TrendPointDto {

    private String label;
    private long totalQuantity;
    private BigDecimal totalRevenue;

    public TrendPointDto() {
    }

    public TrendPointDto(String label, long totalQuantity, BigDecimal totalRevenue) {
        this.label = label;
        this.totalQuantity = totalQuantity;
        this.totalRevenue = totalRevenue;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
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
}
