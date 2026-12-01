package com.trinhthanh.marketplace.platform.internal.error;

import com.trinhthanh.marketplace.platform.PlatformErrorCode;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * The one global advice that turns exceptions into Problem Details (api.md#errors, ADR-0019). Every response carries
 * a {@code code}. Spring MVC's own exceptions are classified here, domain exceptions bring their own code, and
 * anything else is a 500 {@code INTERNAL_ERROR}. {@link IllegalArgumentException} is deliberately not mapped: it is a
 * bug if it gets this far, so it falls into the 500.
 */
@Slf4j
@RestControllerAdvice
public final class ProblemDetailsAdvice extends ResponseEntityExceptionHandler {

    @ExceptionHandler(DomainException.class)
    ResponseEntity<Object> handleDomain(DomainException ex, HttpServletRequest request) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(ex.code().httpStatus());
        ex.responseHeaders().forEach(response::header);
        return response.body(
                Problems.of(ex.code(), ex.code().httpStatus(), ex.getMessage(), request.getRequestURI(), List.of()));
    }

    @ExceptionHandler(PageParameterException.class)
    ResponseEntity<Object> handlePageParameter(PageParameterException ex, HttpServletRequest request) {
        return respond(
                PlatformErrorCode.VALIDATION_FAILED, 400, "Invalid paging parameters.", request, ex.violations());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<Object> handleOptimisticLock(OptimisticLockingFailureException ex, HttpServletRequest request) {
        log.debug("Optimistic lock conflict", ex);
        return respond(PlatformErrorCode.CONCURRENT_MODIFICATION, 409, null, request, List.of());
    }

    /**
     * The one-default index on Addresses is the backstop behind the User-row lock, so a violation is a lost race.
     * Any other integrity violation is not answered here.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Object> handleIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        if (ex.getMessage() == null || !ex.getMessage().contains("uk_addresses_user_id_default")) {
            throw ex;
        }
        log.debug("One-default index violated", ex);
        return respond(PlatformErrorCode.CONCURRENT_MODIFICATION, 409, null, request, List.of());
    }

    /**
     * Security exceptions are not answered here. They are rethrown so Spring Security's exception translation sees
     * them and answers 401 for an anonymous caller and 403 for an authenticated one, through the same Problem
     * Details writer as the filter chain's own rejections.
     */
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    void rethrowSecurityException(RuntimeException ex) {
        throw ex;
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return respond(PlatformErrorCode.INTERNAL_ERROR, 500, null, request, List.of());
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        HttpStatusCode effective = causedByTooLargeBody(ex) ? HttpStatus.CONTENT_TOO_LARGE : status;
        return super.handleHttpMessageNotReadable(ex, headers, effective, request);
    }

    /** Every Spring MVC exception ends up here, so this is where the {@code code} is attached. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        HttpServletRequest servletRequest = ((ServletWebRequest) request).getRequest();
        String detail = null;
        if (body instanceof ProblemDetail original) {
            detail = original.getDetail();
        } else if (ex instanceof ErrorResponse errorResponse) {
            detail = errorResponse.getBody().getDetail();
        }
        ProblemDetail problem = Problems.of(
                classify(ex, statusCode), statusCode.value(), detail, servletRequest.getRequestURI(), errorsOf(ex));
        return createResponseEntity(problem, headers, statusCode, request);
    }

    private static ResponseEntity<Object> respond(
            ErrorCode code,
            int status,
            @Nullable String detail,
            HttpServletRequest request,
            List<FieldViolation> errors) {
        return ResponseEntity.status(status).body(Problems.of(code, status, detail, request.getRequestURI(), errors));
    }

    private static ErrorCode classify(Exception ex, HttpStatusCode status) {
        if (ex instanceof BindException || ex instanceof HandlerMethodValidationException) {
            return PlatformErrorCode.VALIDATION_FAILED;
        }
        if (ex instanceof HttpMessageNotReadableException && causedByTooLargeBody(ex)) {
            return PlatformErrorCode.PAYLOAD_TOO_LARGE;
        }
        if (ex instanceof NoResourceFoundException) {
            return PlatformErrorCode.NOT_FOUND;
        }
        return switch (status.value()) {
            case 400 -> PlatformErrorCode.MALFORMED_REQUEST;
            case 404 -> PlatformErrorCode.NOT_FOUND;
            case 405 -> PlatformErrorCode.METHOD_NOT_ALLOWED;
            case 406 -> PlatformErrorCode.NOT_ACCEPTABLE;
            case 413 -> PlatformErrorCode.PAYLOAD_TOO_LARGE;
            case 415 -> PlatformErrorCode.UNSUPPORTED_MEDIA_TYPE;
            default ->
                status.is5xxServerError() ? PlatformErrorCode.INTERNAL_ERROR : PlatformErrorCode.MALFORMED_REQUEST;
        };
    }

    private static boolean causedByTooLargeBody(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof RequestBodyTooLargeException) {
                return true;
            }
        }
        return false;
    }

    private static List<FieldViolation> errorsOf(Exception ex) {
        List<FieldViolation> errors = new ArrayList<>();
        if (ex instanceof BindException bindException) {
            for (FieldError fieldError : bindException.getBindingResult().getFieldErrors()) {
                errors.add(new FieldViolation(fieldError.getField(), messageOf(fieldError)));
            }
            for (ObjectError objectError : bindException.getBindingResult().getGlobalErrors()) {
                errors.add(new FieldViolation(objectError.getObjectName(), messageOf(objectError)));
            }
        } else if (ex instanceof HandlerMethodValidationException validationException) {
            validationException.getParameterValidationResults().forEach(result -> {
                String parameter = result.getMethodParameter().getParameterName();
                String base = parameter == null ? "parameter" : parameter;
                result.getResolvableErrors().forEach(error -> {
                    String field = error instanceof FieldError fieldError ? fieldError.getField() : base;
                    errors.add(new FieldViolation(field, messageOf(error)));
                });
            });
        }
        errors.sort(Comparator.comparing(FieldViolation::field).thenComparing(FieldViolation::message));
        return errors;
    }

    private static String messageOf(MessageSourceResolvable error) {
        String message = error.getDefaultMessage();
        return message == null ? "is invalid" : message;
    }
}
