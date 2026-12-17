package com.intellistock.dto;

import com.intellistock.entity.SalesRecord;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * API DTO representing a persisted sales record linked to a product.
 */
public class SalesRecordResponse {

    private Long id;
    private Long productId;
    private String productCode;
    private String productName;
    private String category;
    private LocalDate saleDate;
    private int quantitySold;
    private BigDecimal unitPrice;
    private BigDecimal revenue;
    private Integer stockSnapshot;

    public SalesRecordResponse() {
    }

    public static SalesRecordResponse fromEntity(SalesRecord record) {
        SalesRecordResponse dto = new SalesRecordResponse();
        dto.setId(record.getId());
        dto.setProductId(record.getProduct().getId());
        dto.setProductCode(record.getProduct().getProductCode());
        dto.setProductName(record.getProduct().getProductName());
        dto.setCategory(record.getProduct().getCategory());
        dto.setSaleDate(record.getSaleDate());
        dto.setQuantitySold(record.getQuantitySold());
        dto.setUnitPrice(record.getUnitPrice());
        dto.setRevenue(record.getRevenue());
        dto.setStockSnapshot(record.getStockSnapshot());
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public LocalDate getSaleDate() {
        return saleDate;
    }

    public void setSaleDate(LocalDate saleDate) {
        this.saleDate = saleDate;
    }

    public int getQuantitySold() {
        return quantitySold;
    }

    public void setQuantitySold(int quantitySold) {
        this.quantitySold = quantitySold;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public BigDecimal getRevenue() {
        return revenue;
    }

    public void setRevenue(BigDecimal revenue) {
        this.revenue = revenue;
    }

    public Integer getStockSnapshot() {
        return stockSnapshot;
    }

    public void setStockSnapshot(Integer stockSnapshot) {
        this.stockSnapshot = stockSnapshot;
    }
}
