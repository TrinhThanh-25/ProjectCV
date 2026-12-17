package com.trinhthanh.marketplace.platform.internal.error;

import java.util.List;

/** A request header is missing or malformed. Answered as 400 {@code VALIDATION_FAILED} with {@code errors[]}. */
public final class HeaderParameterException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final List<FieldViolation> violations;

    public HeaderParameterException(List<FieldViolation> violations) {
        super("Invalid request header");
        this.violations = List.copyOf(violations);
    }

    public List<FieldViolation> violations() {
        return violations;
    }
}
