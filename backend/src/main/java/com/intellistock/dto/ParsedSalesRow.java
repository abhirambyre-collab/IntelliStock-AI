package com.intellistock.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Represents a single parsed and validated retail sales row from a CSV or Excel file.
 */
public class ParsedSalesRow {

    private LocalDate date;
    private String productId;
    private String productName;
    private String category;
    private int quantitySold;
    private BigDecimal unitPrice;
    private BigDecimal revenue;
    private int currentStock;
    private int supplierLeadTime;

    public ParsedSalesRow() {
    }

    public ParsedSalesRow(
        LocalDate date,
        String productId,
        String productName,
        String category,
        int quantitySold,
        BigDecimal unitPrice,
        BigDecimal revenue,
        int currentStock,
        int supplierLeadTime
    ) {
        this.date = date;
        this.productId = productId;
        this.productName = productName;
        this.category = category;
        this.quantitySold = quantitySold;
        this.unitPrice = unitPrice;
        this.revenue = revenue;
        this.currentStock = currentStock;
        this.supplierLeadTime = supplierLeadTime;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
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

    public int getCurrentStock() {
        return currentStock;
    }

    public void setCurrentStock(int currentStock) {
        this.currentStock = currentStock;
    }

    public int getSupplierLeadTime() {
        return supplierLeadTime;
    }

    public void setSupplierLeadTime(int supplierLeadTime) {
        this.supplierLeadTime = supplierLeadTime;
    }
}
