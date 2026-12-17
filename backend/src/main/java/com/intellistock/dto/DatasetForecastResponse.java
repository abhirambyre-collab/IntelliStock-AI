package com.intellistock.dto;

import com.intellistock.entity.DatasetStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Complete forecast response for a dataset, including persisted 7-day and 30-day
 * predictions per product and aggregated historical vs predicted series.
 */
public class DatasetForecastResponse {

    private Long datasetId;
    private String datasetName;
    private DatasetStatus datasetStatus;
    private boolean analyzed;
    private LocalDateTime analyzedAt;
    private int productCount;
    private List<ForecastViewDto> forecasts;

    public Long getDatasetId() {
        return datasetId;
    }

    public void setDatasetId(Long datasetId) {
        this.datasetId = datasetId;
    }

    public String getDatasetName() {
        return datasetName;
    }

    public void setDatasetName(String datasetName) {
        this.datasetName = datasetName;
    }

    public DatasetStatus getDatasetStatus() {
        return datasetStatus;
    }

    public void setDatasetStatus(DatasetStatus datasetStatus) {
        this.datasetStatus = datasetStatus;
    }

    public boolean isAnalyzed() {
        return analyzed;
    }

    public void setAnalyzed(boolean analyzed) {
        this.analyzed = analyzed;
    }

    public LocalDateTime getAnalyzedAt() {
        return analyzedAt;
    }

    public void setAnalyzedAt(LocalDateTime analyzedAt) {
        this.analyzedAt = analyzedAt;
    }

    public int getProductCount() {
        return productCount;
    }

    public void setProductCount(int productCount) {
        this.productCount = productCount;
    }

    public List<ForecastViewDto> getForecasts() {
        return forecasts;
    }

    public void setForecasts(List<ForecastViewDto> forecasts) {
        this.forecasts = forecasts;
    }
}
