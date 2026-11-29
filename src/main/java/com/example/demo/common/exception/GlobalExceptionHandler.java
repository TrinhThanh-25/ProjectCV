package com.example.demo.common.exception;

import com.example.demo.auth.exception.InvalidRefreshTokenException;
import com.example.demo.common.response.ApiError;
import com.example.demo.payment.exception.PaymentProcessingException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ResponseEntity<ApiError> invalidRefreshToken(
        InvalidRefreshTokenException exception, HttpServletRequest request
    ) {
        return response(HttpStatus.UNAUTHORIZED, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(FilterValidationException.class)
    public ResponseEntity<ApiError> filterValidation(FilterValidationException exception, HttpServletRequest request) {
        return ResponseEntity.badRequest().body(ApiError.builder().timestamp(Instant.now()).status(400).error("Bad Request").message(exception.getMessage()).path(request.getRequestURI()).fieldErrors(Map.of(exception.getField(),exception.getMessage())).build());
    }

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

    @ExceptionHandler({
        DataConsistencyException.class, PaymentProcessingException.class,
        AuthenticationServiceException.class
    })
    public ResponseEntity<ApiError> internalFailure(
        RuntimeException exception,
        HttpServletRequest request
    ) {
        log.error("Internal request failure: {}", exception.getClass().getSimpleName());
        return response(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Internal server error",
            request,
            Map.of()
        );
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> authenticationFailure(
        AuthenticationException exception, HttpServletRequest request
    ) {
        return response(HttpStatus.UNAUTHORIZED, "Authentication failed", request, Map.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> accessDenied(
        AccessDeniedException exception, HttpServletRequest request
    ) {
        return response(HttpStatus.FORBIDDEN, "Access denied", request, Map.of());
    }

    @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<ApiError> persistenceConflict(
        RuntimeException exception, HttpServletRequest request
    ) {
        return response(HttpStatus.CONFLICT, "Data conflict", request, Map.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> unexpectedFailure(
        Exception exception, HttpServletRequest request
    ) {
        log.error("Unexpected request failure: {}", exception.getClass().getSimpleName());
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", request, Map.of());
    }

    /** Keep Spring's status/headers (for example Allow and Accept), while using ApiError. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
        Exception exception, Object body, HttpHeaders headers, HttpStatusCode status,
        WebRequest request
    ) {
        Map<String, String> fields = new LinkedHashMap<>();
        String message = status.is5xxServerError() ? "Internal server error" : reason(status);
        if (!status.is5xxServerError()) {
            if (exception instanceof MethodArgumentNotValidException validation) {
                message = "Validation failed";
                addBindingErrors(fields, validation.getBindingResult().getAllErrors());
            } else if (exception instanceof HandlerMethodValidationException validation) {
                message = "Validation failed";
                for (ParameterValidationResult result : validation.getParameterValidationResults()) {
                    if (result instanceof ParameterErrors errors) {
                        addBindingErrors(fields, errors.getAllErrors());
                    } else {
                        String name = result.getMethodParameter().getParameterName();
                        if (name == null) {
                            name = "arg" + result.getMethodParameter().getParameterIndex();
                        }
                        for (MessageSourceResolvable error : result.getResolvableErrors()) {
                            fields.putIfAbsent(name, validationMessage(error.getDefaultMessage()));
                        }
                    }
                }
                if (!validation.getCrossParameterValidationResults().isEmpty()) {
                    fields.putIfAbsent("_global", "Invalid parameter combination");
                }
            } else if (exception instanceof MissingServletRequestParameterException missing) {
                fields.put(missing.getParameterName(), "Required parameter is missing");
            } else if (exception instanceof TypeMismatchException mismatch
                && mismatch.getPropertyName() != null) {
                fields.put(mismatch.getPropertyName(), "Invalid value");
            }
        }
        String path = ((ServletWebRequest) request).getRequest().getRequestURI();
        return super.handleExceptionInternal(exception, error(status, message, path, fields),
            headers, status, request);
    }

    private void addBindingErrors(Map<String, String> fields, List<ObjectError> errors) {
        for (ObjectError error : errors) {
            String name = error instanceof FieldError field ? field.getField() : "_global";
            fields.putIfAbsent(name, error instanceof FieldError field && field.isBindingFailure()
                ? "Invalid value" : validationMessage(error.getDefaultMessage()));
        }
    }

    private String validationMessage(String message) {
        return message == null || message.isBlank() ? "Invalid value" : message;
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
