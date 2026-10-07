package com.example.demo.catalog.dto.response;

import java.math.BigDecimal;

import com.example.demo.catalog.enums.ProductStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductCardResponse {
    private Long id;
    private String productName;
    private String primaryImageUrl;
    // Price range across variants, in the app's configured currency.
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    // Units sold in completed orders.
    private Long soldCount;
    private ProductStatus productStatus;
    private Double rating;
}
