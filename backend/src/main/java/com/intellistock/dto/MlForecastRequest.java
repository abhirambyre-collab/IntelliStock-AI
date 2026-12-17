package com.intellistock.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Request payload sent from Spring Boot to Python FastAPI ML endpoints.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MlForecastRequest {

    @JsonProperty("dataset_id")
    private Long datasetId;

    private List<Integer> horizons;
    private List<MlProductDto> products;

    @JsonProperty("sales_records")
    private List<MlSalesRecordDto> salesRecords;

    private List<MlForecastResponse.ProductForecast> forecasts;

    public MlForecastRequest() {
    }

    public MlForecastRequest(
        Long datasetId,
        List<Integer> horizons,
        List<MlProductDto> products,
        List<MlSalesRecordDto> salesRecords
    ) {
        this.datasetId = datasetId;
        this.horizons = horizons;
        this.products = products;
        this.salesRecords = salesRecords;
    }

    public Long getDatasetId() {
        return datasetId;
    }

    public void setDatasetId(Long datasetId) {
        this.datasetId = datasetId;
    }

    public List<Integer> getHorizons() {
        return horizons;
    }

    public void setHorizons(List<Integer> horizons) {
        this.horizons = horizons;
    }

    public List<MlProductDto> getProducts() {
        return products;
    }

    public void setProducts(List<MlProductDto> products) {
        this.products = products;
    }

    public List<MlSalesRecordDto> getSalesRecords() {
        return salesRecords;
    }

    public void setSalesRecords(List<MlSalesRecordDto> salesRecords) {
        this.salesRecords = salesRecords;
    }

    public List<MlForecastResponse.ProductForecast> getForecasts() {
        return forecasts;
    }

    public void setForecasts(List<MlForecastResponse.ProductForecast> forecasts) {
        this.forecasts = forecasts;
    }

    public static class MlProductDto {
        @JsonProperty("product_id")
        private Long productId;

        @JsonProperty("product_code")
        private String productCode;

        @JsonProperty("product_name")
        private String productName;

        private String category;

        @JsonProperty("unit_price")
        private double unitPrice;

        @JsonProperty("current_stock")
        private int currentStock;

        @JsonProperty("supplier_lead_time")
        private int supplierLeadTime;

        public MlProductDto() {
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

        public double getUnitPrice() {
            return unitPrice;
        }

        public void setUnitPrice(double unitPrice) {
            this.unitPrice = unitPrice;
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

    public static class MlSalesRecordDto {
        @JsonProperty("product_code")
        private String productCode;

        @JsonProperty("sale_date")
        private String saleDate;

        @JsonProperty("quantity_sold")
        private int quantitySold;

        @JsonProperty("unit_price")
        private double unitPrice;

        private double revenue;

        public MlSalesRecordDto() {
        }

        public String getProductCode() {
            return productCode;
        }

        public void setProductCode(String productCode) {
            this.productCode = productCode;
        }

        public String getSaleDate() {
            return saleDate;
        }

        public void setSaleDate(String saleDate) {
            this.saleDate = saleDate;
        }

        public int getQuantitySold() {
            return quantitySold;
        }

        public void setQuantitySold(int quantitySold) {
            this.quantitySold = quantitySold;
        }

        public double getUnitPrice() {
            return unitPrice;
        }

        public void setUnitPrice(double unitPrice) {
            this.unitPrice = unitPrice;
        }

        public double getRevenue() {
            return revenue;
        }

        public void setRevenue(double revenue) {
            this.revenue = revenue;
        }
    }
}
