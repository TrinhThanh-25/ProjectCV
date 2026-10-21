package com.example.demo.catalog.dto.response;

import com.example.demo.shop.dto.response.ShopSummaryResponse;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class ProductDetailResponse extends ProductCardResponse {

    private Long shopId;
    private Long categoryId;
    private Long reviewCount;
    // Sum of available stock across variants.
    private Long availableStock;
    private List<ProductVariantResponse> variants;
    private CategoryResponse category;
    private ShopSummaryResponse shop;

    private String description;
    private List<String> imageUrls;
}
