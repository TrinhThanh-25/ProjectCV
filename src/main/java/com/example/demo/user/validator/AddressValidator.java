package com.example.demo.user.validator;

import com.example.demo.common.exception.BusinessValidationException;
import com.example.demo.user.entity.Address;
import org.springframework.stereotype.Component;

@Component
public class AddressValidator {

    public void validateDefaultChange(Address address, Boolean makeDefault) {
        if (Boolean.TRUE.equals(address.getIsDefault()) && Boolean.FALSE.equals(makeDefault)) {
            throw new BusinessValidationException("Select another default address before unsetting this address");
        }
    }
}
