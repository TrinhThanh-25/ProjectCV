package com.example.demo.catalog.converter;

import com.example.demo.catalog.dto.request.ProductImageRequest;
import com.example.demo.catalog.dto.response.ProductImageResponse;
import com.example.demo.catalog.entity.ProductImage;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ProductImageConverter {

    public ProductImage toEntity(ProductImageRequest productImageRequest) {
        ProductImage productImage = new ProductImage();
        productImage.setImageUrl(productImageRequest.getImageUrl());
        productImage.setDisplayOrder(productImageRequest.getDisplayOrder());
        return productImage;
    }

    public ProductImageResponse toResponse(ProductImage productImage) {
        ProductImageResponse productImageResponse = new ProductImageResponse();
        productImageResponse.setId(productImage.getId());
        productImageResponse.setImageUrl(productImage.getImageUrl());
        productImageResponse.setDisplayOrder(productImage.getDisplayOrder());
        productImageResponse.setProductId(
            productImage.getProduct() == null ? null : productImage.getProduct().getId()
        );
        return productImageResponse;
    }

    public List<ProductImageResponse> toResponseList(List<ProductImage> productImages) {
        return productImages.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            ProductImageRequest productImageRequest,
            ProductImage productImage
    ) {
        productImage.setImageUrl(productImageRequest.getImageUrl());
        productImage.setDisplayOrder(productImageRequest.getDisplayOrder());
    }
}
