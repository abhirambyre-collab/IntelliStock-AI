package com.intellistock.dto;

import java.util.List;

/**
 * Paginated response wrapper for stored sales records.
 */
public class PagedSalesResponse {

    private List<SalesRecordResponse> records;
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;

    public PagedSalesResponse() {
    }

    public PagedSalesResponse(
        List<SalesRecordResponse> records,
        int page,
        int size,
        long totalElements,
        int totalPages
    ) {
        this.records = records;
        this.page = page;
        this.size = size;
        this.totalElements = totalElements;
        this.totalPages = totalPages;
    }

    public List<SalesRecordResponse> getRecords() {
        return records;
    }

    public void setRecords(List<SalesRecordResponse> records) {
        this.records = records;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }

    public long getTotalElements() {
        return totalElements;
    }

    public void setTotalElements(long totalElements) {
        this.totalElements = totalElements;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public void setTotalPages(int totalPages) {
        this.totalPages = totalPages;
    }
}
