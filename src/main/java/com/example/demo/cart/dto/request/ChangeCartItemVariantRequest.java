package com.example.demo.cart.dto.request;

import com.example.demo.common.exception.BusinessValidationException;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ChangeCartItemVariantRequest {
    @NotNull @Positive
    private Long targetProductVariantId;

    @JsonAnySetter
    public void rejectOtherField(String name, Object value) {
        throw new BusinessValidationException("Unexpected field for this cart operation");
    }
}
