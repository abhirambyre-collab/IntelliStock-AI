package com.intellistock.dto;

import java.math.BigDecimal;

/**
 * Aggregated sales performance for a single product (used for Best/Lowest-selling rankings).
 */
public class ProductSalesSummaryDto {

    private Long productId;
    private String productCode;
    private String productName;
    private String category;
    private long totalQuantitySold;
    private BigDecimal totalRevenue;
    private BigDecimal unitPrice;
    private int currentStock;

    public ProductSalesSummaryDto() {
    }

    public ProductSalesSummaryDto(
        Long productId,
        String productCode,
        String productName,
        String category,
        long totalQuantitySold,
        BigDecimal totalRevenue,
        BigDecimal unitPrice,
        int currentStock
    ) {
        this.productId = productId;
        this.productCode = productCode;
        this.productName = productName;
        this.category = category;
        this.totalQuantitySold = totalQuantitySold;
        this.totalRevenue = totalRevenue;
        this.unitPrice = unitPrice;
        this.currentStock = currentStock;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public String getProductCode() {
        return productCode;
    }

    public void setProductCode(String productCode) {
        this.productCode = productCode;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public long getTotalQuantitySold() {
        return totalQuantitySold;
    }

    public void setTotalQuantitySold(long totalQuantitySold) {
        this.totalQuantitySold = totalQuantitySold;
    }

    public BigDecimal getTotalRevenue() {
        return totalRevenue;
    }

    public void setTotalRevenue(BigDecimal totalRevenue) {
        this.totalRevenue = totalRevenue;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public int getCurrentStock() {
        return currentStock;
    }

    public void setCurrentStock(int currentStock) {
        this.currentStock = currentStock;
    }
}
