package com.intellistock.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Response payload received from Python FastAPI POST /api/ml/forecast.
 */
public class MlForecastResponse {

    @JsonProperty("dataset_id")
    private Long datasetId;

    @JsonProperty("product_count")
    private int productCount;

    private List<String> warnings;
    private List<ProductForecast> forecasts;

    public Long getDatasetId() {
        return datasetId;
    }

    public void setDatasetId(Long datasetId) {
        this.datasetId = datasetId;
    }

    public int getProductCount() {
        return productCount;
    }

    public void setProductCount(int productCount) {
        this.productCount = productCount;
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public void setWarnings(List<String> warnings) {
        this.warnings = warnings;
    }

    public List<ProductForecast> getForecasts() {
        return forecasts;
    }

    public void setForecasts(List<ProductForecast> forecasts) {
        this.forecasts = forecasts;
    }

    public static class ProductForecast {
        @JsonProperty("product_code")
        private String productCode;

        @JsonProperty("product_name")
        private String productName;

        private String category;

        @JsonProperty("days_observed")
        private int daysObserved;

        @JsonProperty("model_used")
        private String modelUsed;

        private Double mae;
        private Double rmse;

        @JsonProperty("reliability_note")
        private String reliabilityNote;

        @JsonProperty("historical_series")
        private List<HistoricalPoint> historicalSeries;

        private List<HorizonForecast> horizons;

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

        public int getDaysObserved() {
            return daysObserved;
        }

        public void setDaysObserved(int daysObserved) {
            this.daysObserved = daysObserved;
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

        public List<HistoricalPoint> getHistoricalSeries() {
            return historicalSeries;
        }

        public void setHistoricalSeries(List<HistoricalPoint> historicalSeries) {
            this.historicalSeries = historicalSeries;
        }

        public List<HorizonForecast> getHorizons() {
            return horizons;
        }

        public void setHorizons(List<HorizonForecast> horizons) {
            this.horizons = horizons;
        }
    }

    public static class HistoricalPoint {
        private String date;

        @JsonProperty("actual_qty")
        private double actualQty;

        public String getDate() {
            return date;
        }

        public void setDate(String date) {
            this.date = date;
        }

        public double getActualQty() {
            return actualQty;
        }

        public void setActualQty(double actualQty) {
            this.actualQty = actualQty;
        }
    }

    public static class HorizonForecast {
        @JsonProperty("horizon_days")
        private int horizonDays;

        @JsonProperty("predicted_total_demand")
        private double predictedTotalDemand;

        @JsonProperty("predicted_daily_avg")
        private double predictedDailyAvg;

        @JsonProperty("daily_predictions")
        private List<DailyPrediction> dailyPredictions;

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

        public List<DailyPrediction> getDailyPredictions() {
            return dailyPredictions;
        }

        public void setDailyPredictions(List<DailyPrediction> dailyPredictions) {
            this.dailyPredictions = dailyPredictions;
        }
    }

    public static class DailyPrediction {
        private String date;

        @JsonProperty("predicted_qty")
        private double predictedQty;

        public String getDate() {
            return date;
        }

        public void setDate(String date) {
            this.date = date;
        }

        public double getPredictedQty() {
            return predictedQty;
        }

        public void setPredictedQty(double predictedQty) {
            this.predictedQty = predictedQty;
        }
    }
}
