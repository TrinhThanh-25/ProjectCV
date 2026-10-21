package com.example.demo.catalog.service;

import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.ProductVariant;
import java.util.List;

public interface ProductVariantService {
    ProductVariant getProductVariantEntity(Long variantId);

    void validateQuantity(ProductVariant variant, Integer quantity);

    void validateQuantity(ProductVariant variant, long quantity);

    int getAvailableStock(ProductVariant variant);

    void reserveStock(Long variantId, Integer quantity);

    void reduceStock(Long variantId, Integer quantity);

    void releaseReservedStock(Long variantId, Integer quantity);
    List<ProductVariant> getProductVariantsEntity(Long productId);
    List<ProductVariantResponse> getProductVariants(Long productId);
}
