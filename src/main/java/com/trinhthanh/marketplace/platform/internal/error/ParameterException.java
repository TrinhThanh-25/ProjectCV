package com.trinhthanh.marketplace.platform.internal.error;

import java.util.List;

/**
 * A request header or a query parameter is missing, malformed or out of range. Answered as 400
 * {@code VALIDATION_FAILED} with {@code errors[]}.
 */
public final class ParameterException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final List<FieldViolation> violations;

    /** @param detail the {@code detail} of the Problem, a full sentence */
    public ParameterException(String detail, List<FieldViolation> violations) {
        super(detail);
        this.violations = List.copyOf(violations);
    }

    public List<FieldViolation> violations() {
        return violations;
    }
}
