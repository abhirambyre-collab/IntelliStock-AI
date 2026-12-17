package com.intellistock.exception;

/**
 * Thrown when attempting to process or import a dataset that has already been persisted.
 */
public class DuplicateImportException extends RuntimeException {

    public DuplicateImportException(String message) {
        super(message);
    }
}
