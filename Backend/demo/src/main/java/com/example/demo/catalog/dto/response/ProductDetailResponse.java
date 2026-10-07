package com.example.demo.catalog.dto.response;

import com.example.demo.shop.dto.response.ShopSummaryResponse;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductDetailResponse extends ProductResponse {
    private Long reviewCount;
    // Sum of available stock across variants.
    private Long availableStock;
    private List<ProductVariantResponse> variants;
    private CategoryResponse category;
    private ShopSummaryResponse shop;
}
