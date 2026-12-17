package com.intellistock.entity;

/**
 * Lifecycle status of an uploaded retail dataset.
 */
public enum DatasetStatus {
    UPLOADED,
    PROCESSING,
    PROCESSED,
    ANALYZED,
    FAILED
}
