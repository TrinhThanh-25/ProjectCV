package com.example.demo.promotion.dto.request;

import com.example.demo.common.validation.FilterParameters;
import com.example.demo.promotion.enums.DiscountType;

import lombok.Data;

@Data
public class VoucherFilter {
    private String availability;
    private DiscountType discountType;
    private Boolean applicableToCart;

    public void validate() {
        if (availability != null
                && !availability.equals("active")
                && !availability.equals("upcoming"))
            FilterParameters.fail("availability must be active or upcoming");
    }
}
