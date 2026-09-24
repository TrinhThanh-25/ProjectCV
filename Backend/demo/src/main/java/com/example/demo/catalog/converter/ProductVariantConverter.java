package com.example.demo.catalog.converter;

import com.example.demo.catalog.dto.request.ProductVariantRequest;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.ProductVariant;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ProductVariantConverter {

    public ProductVariant toEntity(ProductVariantRequest productVariantRequest) {
        ProductVariant productVariant = new ProductVariant();
        productVariant.setSku(productVariantRequest.getSku());
        productVariant.setOptionCombination(productVariantRequest.getOptionCombination());
        productVariant.setSellingPrice(productVariantRequest.getSellingPrice());
        productVariant.setWeight(productVariantRequest.getWeight());
        return productVariant;
    }

    public ProductVariantResponse toResponse(ProductVariant productVariant) {
        ProductVariantResponse productVariantResponse = new ProductVariantResponse();
        productVariantResponse.setId(productVariant.getId());
        productVariantResponse.setSku(productVariant.getSku());
        productVariantResponse.setOptionCombination(productVariant.getOptionCombination());
        productVariantResponse.setSellingPrice(productVariant.getSellingPrice());
        productVariantResponse.setWeight(productVariant.getWeight());
        productVariantResponse.setProductId(
            productVariant.getProduct() == null ? null : productVariant.getProduct().getId()
        );
        return productVariantResponse;
    }

    public List<ProductVariantResponse> toResponseList(List<ProductVariant> productVariants) {
        return productVariants.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            ProductVariantRequest productVariantRequest,
            ProductVariant productVariant
    ) {
        productVariant.setSku(productVariantRequest.getSku());
        productVariant.setOptionCombination(productVariantRequest.getOptionCombination());
        productVariant.setSellingPrice(productVariantRequest.getSellingPrice());
        productVariant.setWeight(productVariantRequest.getWeight());
    }
}
