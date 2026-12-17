package com.intellistock.exception;

/**
 * Thrown when the external Python FastAPI ML service is unreachable or returns an error.
 */
public class MlServiceException extends RuntimeException {

    public MlServiceException(String message) {
        super(message);
    }

    public MlServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
