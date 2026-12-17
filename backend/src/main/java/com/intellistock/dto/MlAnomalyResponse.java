package com.intellistock.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Response payload received from Python FastAPI POST /api/ml/anomalies.
 */
public class MlAnomalyResponse {

    @JsonProperty("dataset_id")
    private Long datasetId;

    @JsonProperty("product_count")
    private int productCount;

    @JsonProperty("total_anomalies")
    private int totalAnomalies;

    @JsonProperty("spike_count")
    private int spikeCount;

    @JsonProperty("drop_count")
    private int dropCount;

    private List<MlAnomalyItem> anomalies;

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

    public int getTotalAnomalies() {
        return totalAnomalies;
    }

    public void setTotalAnomalies(int totalAnomalies) {
        this.totalAnomalies = totalAnomalies;
    }

    public int getSpikeCount() {
        return spikeCount;
    }

    public void setSpikeCount(int spikeCount) {
        this.spikeCount = spikeCount;
    }

    public int getDropCount() {
        return dropCount;
    }

    public void setDropCount(int dropCount) {
        this.dropCount = dropCount;
    }

    public List<MlAnomalyItem> getAnomalies() {
        return anomalies;
    }

    public void setAnomalies(List<MlAnomalyItem> anomalies) {
        this.anomalies = anomalies;
    }

    public static class MlAnomalyItem {
        @JsonProperty("product_code")
        private String productCode;

        @JsonProperty("product_name")
        private String productName;

        private String category;

        @JsonProperty("anomaly_date")
        private String anomalyDate;

        @JsonProperty("actual_quantity")
        private int actualQuantity;

        @JsonProperty("expected_quantity")
        private double expectedQuantity;

        @JsonProperty("deviation_score")
        private double deviationScore;

        @JsonProperty("anomaly_type")
        private String anomalyType;

        @JsonProperty("detection_method")
        private String detectionMethod;

        private String reason;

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

        public String getAnomalyDate() {
            return anomalyDate;
        }

        public void setAnomalyDate(String anomalyDate) {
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
}
