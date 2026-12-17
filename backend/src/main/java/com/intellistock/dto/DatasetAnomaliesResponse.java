package com.intellistock.dto;

import java.util.List;

/**
 * Aggregated anomaly scan results for a dataset.
 */
public class DatasetAnomaliesResponse {

    private Long datasetId;
    private String datasetName;
    private boolean scanned;
    private int totalAnomalies;
    private int spikeCount;
    private int dropCount;
    private List<AnomalyRecordDto> anomalies;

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

    public boolean isScanned() {
        return scanned;
    }

    public void setScanned(boolean scanned) {
        this.scanned = scanned;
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

    public List<AnomalyRecordDto> getAnomalies() {
        return anomalies;
    }

    public void setAnomalies(List<AnomalyRecordDto> anomalies) {
        this.anomalies = anomalies;
    }
}
