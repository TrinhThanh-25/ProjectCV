package com.example.demo.catalog.dto.request;

import com.example.demo.common.validation.FilterParameters;

import jakarta.validation.constraints.*;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductFilter {
    @DecimalMin("0")
    private BigDecimal minPrice;

    @DecimalMin("0")
    private BigDecimal maxPrice;

    @Min(1)
    @Max(5)
    private Integer minRating;

    private Boolean inStock;

    public void validate() {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0)
            FilterParameters.fail("Price range is reversed");
    }
}
