package com.trinhthanh.marketplace.shared.error;

/** Base of every business-rule failure. Unchecked, so it rolls the transaction back. */
public class DomainException extends RuntimeException {

    private final ErrorCode code;

    public DomainException(ErrorCode code, String detail) {
        super(detail);
        this.code = code; // NullAway rejects null at compile time; a throw here trips SpotBugs CT_CONSTRUCTOR_THROW
    }

    public ErrorCode code() {
        return code;
    }
}
