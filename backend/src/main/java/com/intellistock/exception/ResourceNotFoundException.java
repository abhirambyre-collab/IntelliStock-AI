package com.intellistock.exception;

/**
 * Thrown when a requested dataset or analysis resource cannot be found.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
