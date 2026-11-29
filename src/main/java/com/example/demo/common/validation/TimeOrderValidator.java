package com.example.demo.common.validation;

import jakarta.validation.ConstraintDeclarationException;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.Instant;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.PropertyAccessorFactory;

public class TimeOrderValidator implements ConstraintValidator<TimeOrder, Object> {
    private String start;
    private String end;
    private boolean allowEqual;

    @Override
    public void initialize(TimeOrder constraint) {
        start = constraint.start();
        end = constraint.end();
        allowEqual = constraint.allowEqual();
    }

    @Override
    public boolean isValid(Object value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        BeanWrapper properties = PropertyAccessorFactory.forBeanPropertyAccess(value);
        if (!properties.isReadableProperty(start) || !properties.isReadableProperty(end)
            || properties.getPropertyType(start) != Instant.class
            || properties.getPropertyType(end) != Instant.class) {
            throw new ConstraintDeclarationException("TimeOrder requires readable Instant properties");
        }
        Instant startTime = (Instant) properties.getPropertyValue(start);
        Instant endTime = (Instant) properties.getPropertyValue(end);
        if (startTime == null || endTime == null || endTime.isAfter(startTime)
            || (allowEqual && endTime.equals(startTime))) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
            .addPropertyNode(end).addConstraintViolation();
        return false;
    }
}
