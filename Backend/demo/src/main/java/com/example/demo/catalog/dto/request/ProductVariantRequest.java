package com.example.demo.catalog.dto.request;

import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;

@Getter
@Setter
public class ProductVariantRequest {
    private String sku;
    private String optionCombination;
    private BigDecimal sellingPrice;
    private BigDecimal weight;
    private Long productId;
}
