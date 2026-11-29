package com.example.demo.idempotency.application;

import com.example.demo.common.exception.BusinessValidationException;
import java.util.List;

public final class IdempotencyKeyValidator {
    private IdempotencyKeyValidator() {}

    public static String validate(List<String> values) {
        if (values == null || values.size() != 1 || values.getFirst() == null
            || !values.getFirst().matches("[A-Za-z0-9._:-]{1,128}")) {
            throw new BusinessValidationException("Exactly one valid Idempotency-Key header is required");
        }
        return values.getFirst();
    }
}
