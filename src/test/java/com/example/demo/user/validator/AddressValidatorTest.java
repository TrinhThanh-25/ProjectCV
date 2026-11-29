package com.example.demo.user.validator;

import static com.example.demo.testdata.user.AddressTestData.address;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.common.exception.BusinessValidationException;
import com.example.demo.user.entity.Address;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AddressValidatorTest {

    private final AddressValidator validator = new AddressValidator();

    @ParameterizedTest(name = "current default={0}, requested default={1} → allowed")
    @CsvSource(value = {
        "true,true", "true,NULL", "false,true", "false,false", "false,NULL",
        "NULL,true", "NULL,false", "NULL,NULL"
    }, nullValues = "NULL")
    void validateDefaultChange_shouldAllowChangesThatDoNotUnsetDefault(Boolean current, Boolean requested) {
        Address address = address();
        address.setIsDefault(current);

        assertDoesNotThrow(() -> validator.validateDefaultChange(address, requested));
    }

    @Test
    void validateDefaultChange_shouldRejectUnsettingCurrentDefault() {
        Address address = address();
        address.setIsDefault(true);

        assertThrows(BusinessValidationException.class, () -> validator.validateDefaultChange(address, false));
    }
}
