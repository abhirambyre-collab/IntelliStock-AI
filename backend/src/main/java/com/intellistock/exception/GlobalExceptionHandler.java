package com.intellistock.exception;

import com.intellistock.dto.ApiErrorResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

/**
 * Centralized exception handler converting exceptions into clean, safe JSON HTTP responses
 * without leaking internal SQL details or database credentials.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiErrorResponse> handleBadRequest(BadRequestException ex) {
        return buildResponse(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage(), Collections.emptyList());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return buildResponse(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), Collections.emptyList());
    }

    @ExceptionHandler(DuplicateImportException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicateImport(DuplicateImportException ex) {
        return buildResponse(HttpStatus.CONFLICT, "Duplicate Import", ex.getMessage(), Collections.emptyList());
    }

    @ExceptionHandler(MlServiceException.class)
    public ResponseEntity<ApiErrorResponse> handleMlServiceError(MlServiceException ex) {
        return buildResponse(HttpStatus.SERVICE_UNAVAILABLE, "ML Service Unavailable", ex.getMessage(), Collections.emptyList());
    }

    @ExceptionHandler(DataAccessResourceFailureException.class)
    public ResponseEntity<ApiErrorResponse> handleDatabaseUnavailable(DataAccessResourceFailureException ex) {
        return buildResponse(
            HttpStatus.SERVICE_UNAVAILABLE,
            "Database Unavailable",
            "Unable to reach the MySQL database. Please verify the database service is running.",
            Collections.emptyList()
        );
    }

    @ExceptionHandler({DataAccessException.class, TransactionSystemException.class})
    public ResponseEntity<ApiErrorResponse> handleDatabaseFailure(Exception ex) {
        return buildResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Database Operation Failed",
            "A database transaction error occurred while storing or reading records.",
            Collections.emptyList()
        );
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        return buildResponse(
            HttpStatus.PAYLOAD_TOO_LARGE,
            "File Too Large",
            "Uploaded file exceeds the maximum allowed limit of 200 MB.",
            Collections.emptyList()
        );
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingPart(MissingServletRequestPartException ex) {
        return buildResponse(
            HttpStatus.BAD_REQUEST,
            "Missing Upload File",
            "Please select a CSV or Excel file in the 'file' form field.",
            Collections.emptyList()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        List<String> details = ex.getBindingResult().getFieldErrors().stream()
            .map(err -> err.getField() + ": " + err.getDefaultMessage())
            .toList();
        return buildResponse(HttpStatus.BAD_REQUEST, "Validation Failed", "Invalid request parameters.", details);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex) {
        return buildResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Internal Server Error",
            "An unexpected error occurred while processing your request.",
            Collections.emptyList()
        );
    }

    private ResponseEntity<ApiErrorResponse> buildResponse(
        HttpStatus status,
        String error,
        String message,
        List<String> details
    ) {
        ApiErrorResponse body = new ApiErrorResponse(Instant.now(), status.value(), error, message, details);
        return ResponseEntity.status(status).body(body);
    }
}
