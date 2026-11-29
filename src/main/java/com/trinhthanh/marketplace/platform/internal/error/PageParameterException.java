package com.trinhthanh.marketplace.platform.internal.error;

import java.util.List;

/** A page or size query parameter is out of range. Answered as 400 {@code VALIDATION_FAILED} with {@code errors[]}. */
public final class PageParameterException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final List<FieldViolation> violations;

    public PageParameterException(List<FieldViolation> violations) {
        super("Invalid paging parameters");
        this.violations = List.copyOf(violations);
    }

    public List<FieldViolation> violations() {
        return violations;
    }
}
