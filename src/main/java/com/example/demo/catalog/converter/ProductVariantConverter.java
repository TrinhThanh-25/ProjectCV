package com.example.demo.catalog.converter;

import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.util.ProductVariantUtils;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ProductVariantConverter {

    public ProductVariantResponse toResponse(ProductVariant productVariant) {
        int availableStock = ProductVariantUtils.getAvailableStock(productVariant);
        return ProductVariantResponse.builder()
            .id(productVariant.getId())
            .sku(productVariant.getSku())
            .optionCombination(productVariant.getOptionCombination())
            .sellingPrice(productVariant.getSellingPrice())
            .weight(productVariant.getWeight())
            .imageId(productVariant.getImage() == null ? null : productVariant.getImage().getId())
            .productId(
                productVariant.getProduct() == null ? null : productVariant.getProduct().getId()
            )
            .availableStock(availableStock)
            .purchasable(ProductVariantUtils.isPurchasable(productVariant))
            .build();
    }

    public List<ProductVariantResponse> toResponseList(List<ProductVariant> productVariants) {
        return productVariants.stream().map(this::toResponse).toList();
    }
}
