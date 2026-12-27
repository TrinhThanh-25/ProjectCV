package com.trinhthanh.marketplace.platform.exception;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/**
 * The cross-cutting error codes (api.md#error-code-catalog). They carry no module prefix, and only {@code platform}
 * declares unprefixed codes (ADR-0019). Codes are never renamed or reused for another meaning.
 */
public enum PlatformErrorCode implements ErrorCode {
    VALIDATION_FAILED(400, "The request failed validation."),
    MALFORMED_REQUEST(400, "The request is malformed."),
    AUTHENTICATION_REQUIRED(401, "A valid access token is required."),
    ACCESS_DENIED(403, "You are not allowed to do this."),
    NOT_FOUND(404, "No route matches the request."),
    METHOD_NOT_ALLOWED(405, "The route does not support this method."),
    NOT_ACCEPTABLE(406, "None of the acceptable response formats can be produced."),
    CONCURRENT_MODIFICATION(409, "The resource was modified by someone else. Reload it and try again."),
    IDEMPOTENCY_REQUEST_IN_PROGRESS(409, "A request with this idempotency key is still in progress."),
    PAYLOAD_TOO_LARGE(413, "The request body is too large."),
    UNSUPPORTED_MEDIA_TYPE(415, "The request content type is not supported."),
    IDEMPOTENCY_KEY_PAYLOAD_MISMATCH(422, "This idempotency key was already used with a different request."),
    RATE_LIMITED(429, "Too many requests. Try again later."),
    INTERNAL_ERROR(500, "Something went wrong on our side.");

    private final int httpStatus;
    private final String description;

    PlatformErrorCode(int httpStatus, String description) {
        this.httpStatus = httpStatus;
        this.description = description;
    }

    @Override
    public int httpStatus() {
        return httpStatus;
    }

    @Override
    public String description() {
        return description;
    }
}
