package com.intellistock.dto;

import com.intellistock.entity.RestockRecommendation;

/**
 * Frontend-friendly restocking recommendation DTO stored in MySQL.
 */
public class RestockRecommendationDto {

    private Long id;
    private Long productId;
    private String productCode;
    private String productName;
    private String category;
    private int currentStock;
    private double predictedDemand7d;
    private double predictedDemand30d;
    private double avgDailyDemand;
    private int supplierLeadTime;
    private double expectedLeadTimeDemand;
    private double safetyStock;
    private double reorderPoint;
    private double targetStockLevel;
    private int recommendedOrderQty;
    private String stockStatus;
    private String explanation;

    public static RestockRecommendationDto fromEntity(RestockRecommendation entity) {
        RestockRecommendationDto dto = new RestockRecommendationDto();
        dto.setId(entity.getId());
        dto.setProductId(entity.getProduct().getId());
        dto.setProductCode(entity.getProduct().getProductCode());
        dto.setProductName(entity.getProduct().getProductName());
        dto.setCategory(entity.getProduct().getCategory());
        dto.setCurrentStock(entity.getCurrentStock());
        dto.setPredictedDemand7d(entity.getPredictedDemand7d());
        dto.setPredictedDemand30d(entity.getPredictedDemand30d());
        dto.setAvgDailyDemand(entity.getAvgDailyDemand());
        dto.setSupplierLeadTime(entity.getSupplierLeadTime());
        dto.setExpectedLeadTimeDemand(entity.getExpectedLeadTimeDemand());
        dto.setSafetyStock(entity.getSafetyStock());
        dto.setReorderPoint(entity.getReorderPoint());
        dto.setTargetStockLevel(entity.getTargetStockLevel());
        dto.setRecommendedOrderQty(entity.getRecommendedOrderQty());
        dto.setStockStatus(entity.getStockStatus());
        dto.setExplanation(entity.getExplanation());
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
}
