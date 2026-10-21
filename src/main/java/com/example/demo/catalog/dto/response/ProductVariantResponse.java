package com.example.demo.catalog.dto.response;

import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ProductVariantResponse {

    private Long id;
    private String sku;
    private String optionCombination;
    private BigDecimal sellingPrice;
    private BigDecimal weight;
    private String imageUrl;
    private Long productId;
    // max(onHandQuantity - reservedQuantity, 0); null means not yet calculated.
    private Integer availableStock;
    private Boolean purchasable;
}
