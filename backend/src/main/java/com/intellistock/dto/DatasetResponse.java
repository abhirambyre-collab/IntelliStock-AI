package com.intellistock.dto;

import com.intellistock.entity.Dataset;
import com.intellistock.entity.DatasetStatus;

import java.time.LocalDateTime;

/**
 * API response DTO representing metadata and validation summary of an uploaded dataset.
 */
public class DatasetResponse {

    private Long id;
    private String datasetName;
    private String originalFilename;
    private String fileType;
    private int totalRows;
    private int validRows;
    private int duplicateRowsSkipped;
    private int invalidRowsSkipped;
    private DatasetStatus status;
    private String errorMessage;
    private LocalDateTime uploadedAt;
    private LocalDateTime processedAt;
    private LocalDateTime analyzedAt;

    public DatasetResponse() {
    }

    public static DatasetResponse fromEntity(Dataset dataset) {
        DatasetResponse dto = new DatasetResponse();
        dto.setId(dataset.getId());
        dto.setDatasetName(dataset.getDatasetName());
        dto.setOriginalFilename(dataset.getOriginalFilename());
        dto.setFileType(dataset.getFileType());
        dto.setTotalRows(dataset.getTotalRows());
        dto.setValidRows(dataset.getValidRows());
        dto.setDuplicateRowsSkipped(dataset.getDuplicateRowsSkipped());
        dto.setInvalidRowsSkipped(dataset.getInvalidRowsSkipped());
        dto.setStatus(dataset.getStatus());
        dto.setErrorMessage(dataset.getErrorMessage());
        dto.setUploadedAt(dataset.getUploadedAt());
        dto.setProcessedAt(dataset.getProcessedAt());
        dto.setAnalyzedAt(dataset.getAnalyzedAt());
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getDatasetName() {
        return datasetName;
    }

    public void setDatasetName(String datasetName) {
        this.datasetName = datasetName;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    public String getFileType() {
        return fileType;
    }

    public void setFileType(String fileType) {
        this.fileType = fileType;
    }

    public int getTotalRows() {
        return totalRows;
    }

    public void setTotalRows(int totalRows) {
        this.totalRows = totalRows;
    }

    public int getValidRows() {
        return validRows;
    }

    public void setValidRows(int validRows) {
        this.validRows = validRows;
    }

    public int getDuplicateRowsSkipped() {
        return duplicateRowsSkipped;
    }

    public void setDuplicateRowsSkipped(int duplicateRowsSkipped) {
        this.duplicateRowsSkipped = duplicateRowsSkipped;
    }

    public int getInvalidRowsSkipped() {
        return invalidRowsSkipped;
    }

    public void setInvalidRowsSkipped(int invalidRowsSkipped) {
        this.invalidRowsSkipped = invalidRowsSkipped;
    }

    public DatasetStatus getStatus() {
        return status;
    }

    public void setStatus(DatasetStatus status) {
        this.status = status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    public void setUploadedAt(LocalDateTime uploadedAt) {
        this.uploadedAt = uploadedAt;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }

    public LocalDateTime getAnalyzedAt() {
        return analyzedAt;
    }

    public void setAnalyzedAt(LocalDateTime analyzedAt) {
        this.analyzedAt = analyzedAt;
    }
}
