package com.trinhthanh.marketplace.shared.error;

/**
 * A domain resource that doesn't exist, or that belongs to someone else (the same code in both cases). The code must
 * be a 404 code.
 */
public class ResourceNotFoundException extends DomainException {

    private static final int NOT_FOUND = 404;

    public ResourceNotFoundException(ErrorCode code) {
        super(requireNotFound(code), code.description());
    }

    public ResourceNotFoundException(ErrorCode code, String detail) {
        super(requireNotFound(code), detail);
    }

    private static ErrorCode requireNotFound(ErrorCode code) {
        if (code.httpStatus() != NOT_FOUND) {
            throw new IllegalArgumentException(
                    "ResourceNotFoundException needs a 404 code, but " + code.name() + " is " + code.httpStatus());
        }
        return code;
    }
}
