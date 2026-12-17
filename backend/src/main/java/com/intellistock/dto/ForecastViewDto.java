package com.intellistock.dto;

import java.util.List;

/**
 * Frontend-friendly forecast DTO for a single product & horizon stored in MySQL.
 */
public class ForecastViewDto {

    private Long productId;
    private String productCode;
    private String productName;
    private String category;
    private int horizonDays;
    private double predictedTotalDemand;
    private double predictedDailyAvg;
    private String modelUsed;
    private Double mae;
    private Double rmse;
    private String reliabilityNote;
    private List<MlForecastResponse.HistoricalPoint> historicalSeries;
    private List<MlForecastResponse.DailyPrediction> dailyPredictions;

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

    public int getHorizonDays() {
        return horizonDays;
    }

    public void setHorizonDays(int horizonDays) {
        this.horizonDays = horizonDays;
    }

    public double getPredictedTotalDemand() {
        return predictedTotalDemand;
    }

    public void setPredictedTotalDemand(double predictedTotalDemand) {
        this.predictedTotalDemand = predictedTotalDemand;
    }

    public double getPredictedDailyAvg() {
        return predictedDailyAvg;
    }

    public void setPredictedDailyAvg(double predictedDailyAvg) {
        this.predictedDailyAvg = predictedDailyAvg;
    }

    public String getModelUsed() {
        return modelUsed;
    }

    public void setModelUsed(String modelUsed) {
        this.modelUsed = modelUsed;
    }

    public Double getMae() {
        return mae;
    }

    public void setMae(Double mae) {
        this.mae = mae;
    }

    public Double getRmse() {
        return rmse;
    }

    public void setRmse(Double rmse) {
        this.rmse = rmse;
    }

    public String getReliabilityNote() {
        return reliabilityNote;
    }

    public void setReliabilityNote(String reliabilityNote) {
        this.reliabilityNote = reliabilityNote;
    }

    public List<MlForecastResponse.HistoricalPoint> getHistoricalSeries() {
        return historicalSeries;
    }

    public void setHistoricalSeries(List<MlForecastResponse.HistoricalPoint> historicalSeries) {
        this.historicalSeries = historicalSeries;
    }

    public List<MlForecastResponse.DailyPrediction> getDailyPredictions() {
        return dailyPredictions;
    }

    public void setDailyPredictions(List<MlForecastResponse.DailyPrediction> dailyPredictions) {
        this.dailyPredictions = dailyPredictions;
    }
}
