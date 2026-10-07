package com.example.demo.catalog.service;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import java.util.List;

public interface ProductService {
    List<ProductCardResponse> getProducts();

    ProductDetailResponse getProduct(Long productId);

    List<ProductVariantResponse> getProductVariants(Long productId);

    List<ProductCardResponse> getProductsForShop(Long shopId);

}
