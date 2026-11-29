package com.example.demo.common.validation;

import jakarta.validation.ConstraintDeclarationException;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.nio.charset.StandardCharsets;

public class Utf8SizeValidator implements ConstraintValidator<Utf8Size, CharSequence> {
    private int max;

    @Override
    public void initialize(Utf8Size constraint) {
        if (constraint.max() < 0) {
            throw new ConstraintDeclarationException("Utf8Size max must be non-negative");
        }
        max = constraint.max();
    }

    @Override
    public boolean isValid(CharSequence value, ConstraintValidatorContext context) {
        return value == null || value.toString().getBytes(StandardCharsets.UTF_8).length <= max;
    }
}
