package com.example.demo.catalog.dto.response;

import com.example.demo.catalog.enums.ProductStatus;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class ProductCardResponse {

    private Long id;
    private String productName;
    private String primaryImageUrl;
    // Price range across variants, in VND.
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    // Units sold in completed orders.
    private Long soldCount;
    private ProductStatus productStatus;
    private Double rating;
}
