package com.example.demo.catalog.dto.response;

import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;

@Getter
@Setter
public class ProductVariantResponse {
    private Long id;
    private String sku;
    private String optionCombination;
    private BigDecimal sellingPrice;
    private BigDecimal weight;
    private Long productId;
}
