package com.intellistock.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Response payload received from Python FastAPI POST /api/ml/restock.
 */
public class MlRestockResponse {

    @JsonProperty("dataset_id")
    private Long datasetId;

    @JsonProperty("product_count")
    private int productCount;

    @JsonProperty("items_needing_restock")
    private int itemsNeedingRestock;

    private List<MlRestockItem> recommendations;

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

    public int getItemsNeedingRestock() {
        return itemsNeedingRestock;
    }

    public void setItemsNeedingRestock(int itemsNeedingRestock) {
        this.itemsNeedingRestock = itemsNeedingRestock;
    }

    public List<MlRestockItem> getRecommendations() {
        return recommendations;
    }

    public void setRecommendations(List<MlRestockItem> recommendations) {
        this.recommendations = recommendations;
    }

    public static class MlRestockItem {
        @JsonProperty("product_code")
        private String productCode;

        @JsonProperty("product_name")
        private String productName;

        private String category;

        @JsonProperty("current_stock")
        private int currentStock;

        @JsonProperty("predicted_demand_7d")
        private double predictedDemand7d;

        @JsonProperty("predicted_demand_30d")
        private double predictedDemand30d;

        @JsonProperty("avg_daily_demand")
        private double avgDailyDemand;

        @JsonProperty("supplier_lead_time")
        private int supplierLeadTime;

        @JsonProperty("expected_lead_time_demand")
        private double expectedLeadTimeDemand;

        @JsonProperty("safety_stock")
        private double safetyStock;

        @JsonProperty("reorder_point")
        private double reorderPoint;

        @JsonProperty("target_stock_level")
        private double targetStockLevel;

        @JsonProperty("recommended_order_qty")
        private int recommendedOrderQty;

        @JsonProperty("stock_status")
        private String stockStatus;

        private String explanation;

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
}
