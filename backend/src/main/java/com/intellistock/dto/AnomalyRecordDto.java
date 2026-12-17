package com.intellistock.dto;

import com.intellistock.entity.AnomalyRecord;

import java.time.LocalDate;

/**
 * Frontend-friendly DTO representing a detected sales anomaly stored in MySQL.
 */
public class AnomalyRecordDto {

    private Long id;
    private Long productId;
    private String productCode;
    private String productName;
    private String category;
    private LocalDate anomalyDate;
    private int actualQuantity;
    private double expectedQuantity;
    private double deviationScore;
    private String anomalyType;
    private String detectionMethod;
    private String reason;

    public static AnomalyRecordDto fromEntity(AnomalyRecord entity) {
        AnomalyRecordDto dto = new AnomalyRecordDto();
        dto.setId(entity.getId());
        dto.setProductId(entity.getProduct().getId());
        dto.setProductCode(entity.getProduct().getProductCode());
        dto.setProductName(entity.getProduct().getProductName());
        dto.setCategory(entity.getProduct().getCategory());
        dto.setAnomalyDate(entity.getAnomalyDate());
        dto.setActualQuantity(entity.getActualQuantity());
        dto.setExpectedQuantity(entity.getExpectedQuantity());
        dto.setDeviationScore(entity.getDeviationScore());
        dto.setAnomalyType(entity.getAnomalyType());
        dto.setDetectionMethod(entity.getDetectionMethod());
        dto.setReason(entity.getReason());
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

    public LocalDate getAnomalyDate() {
        return anomalyDate;
    }

    public void setAnomalyDate(LocalDate anomalyDate) {
        this.anomalyDate = anomalyDate;
    }

    public int getActualQuantity() {
        return actualQuantity;
    }

    public void setActualQuantity(int actualQuantity) {
        this.actualQuantity = actualQuantity;
    }

    public double getExpectedQuantity() {
        return expectedQuantity;
    }

    public void setExpectedQuantity(double expectedQuantity) {
        this.expectedQuantity = expectedQuantity;
    }

    public double getDeviationScore() {
        return deviationScore;
    }

    public void setDeviationScore(double deviationScore) {
        this.deviationScore = deviationScore;
    }

    public String getAnomalyType() {
        return anomalyType;
    }

    public void setAnomalyType(String anomalyType) {
        this.anomalyType = anomalyType;
    }

    public String getDetectionMethod() {
        return detectionMethod;
    }

    public void setDetectionMethod(String detectionMethod) {
        this.detectionMethod = detectionMethod;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
