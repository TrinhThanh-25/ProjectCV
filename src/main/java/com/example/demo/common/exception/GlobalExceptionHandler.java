package com.example.demo.common.exception;

import com.example.demo.common.response.ApiError;
import com.example.demo.payment.exception.PaymentProcessingException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessValidationException.class)
    public ResponseEntity<ApiError> businessValidation(
        BusinessValidationException exception,
        HttpServletRequest request
    ) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(BusinessConflictException.class)
    public ResponseEntity<ApiError> businessConflict(
        BusinessConflictException exception,
        HttpServletRequest request
    ) {
        return response(HttpStatus.CONFLICT, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> resourceNotFound(
        ResourceNotFoundException exception,
        HttpServletRequest request
    ) {
        return response(HttpStatus.NOT_FOUND, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler({ DataConsistencyException.class, PaymentProcessingException.class })
    public ResponseEntity<ApiError> internalFailure(
        RuntimeException exception,
        HttpServletRequest request
    ) {
        return response(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Internal server error",
            request,
            Map.of()
        );
    }

    private ResponseEntity<ApiError> response(
        HttpStatus status,
        String message,
        HttpServletRequest request,
        Map<String, String> fields
    ) {
        return ResponseEntity.status(status).body(
            error(status, message, request.getRequestURI(), fields)
        );
    }

    private ApiError error(
        HttpStatusCode status,
        String message,
        String path,
        Map<String, String> fields
    ) {
        String title = reason(status);
        return ApiError.builder()
            .timestamp(Instant.now())
            .status(status.value())
            .error(title)
            .message(message == null || message.isBlank() ? title : message)
            .path(path)
            .fieldErrors(Map.copyOf(fields))
            .build();
    }

    private String reason(HttpStatusCode status) {
        HttpStatus knownStatus = HttpStatus.resolve(status.value());
        return knownStatus == null ? "HTTP error" : knownStatus.getReasonPhrase();
    }
}
