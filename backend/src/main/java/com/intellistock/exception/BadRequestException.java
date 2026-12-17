package com.intellistock.exception;

/**
 * Thrown when client input or an uploaded dataset fails validation.
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
