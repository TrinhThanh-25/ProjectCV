package com.trinhthanh.marketplace.shared.error;

import java.util.Map;

/**
 * Base of every business-rule failure. Unchecked, so it rolls the transaction back. It may carry response headers
 * that belong to the failure, such as {@code Retry-After}; the web advice copies them onto the response.
 */
public class DomainException extends RuntimeException {

    private final ErrorCode code;
    private final Map<String, String> responseHeaders;

    /** A failure whose detail is the code's catalog description. */
    public DomainException(ErrorCode code) {
        this(code, code.description(), Map.of());
    }

    /** A failure whose detail is the code's catalog description, with response headers. */
    public DomainException(ErrorCode code, Map<String, String> responseHeaders) {
        this(code, code.description(), responseHeaders);
    }

    public DomainException(ErrorCode code, String detail) {
        this(code, detail, Map.of());
    }

    public DomainException(ErrorCode code, String detail, Map<String, String> responseHeaders) {
        super(detail);
        this.code = code; // NullAway rejects null at compile time; a throw here trips SpotBugs CT_CONSTRUCTOR_THROW
        this.responseHeaders = Map.copyOf(responseHeaders);
    }

    public ErrorCode code() {
        return code;
    }

    /** Headers to send with the error response. Never null, usually empty. */
    public Map<String, String> responseHeaders() {
        return responseHeaders;
    }
}
