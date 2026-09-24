package com.example.demo.catalog.service;

import com.example.demo.catalog.dto.request.ProductRequest;
import com.example.demo.catalog.dto.response.CategoryResponse;
import com.example.demo.catalog.dto.response.ProductImageResponse;
import com.example.demo.catalog.dto.response.ProductResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import java.util.List;

public interface ProductService {
    List<ProductResponse> getAllProducts();

    ProductResponse getProductById(Long productId);

    CategoryResponse getProductCategory(Long productId);

    List<ProductVariantResponse> getProductVariants(Long productId);

    List<ProductImageResponse> getProductImages(Long productId);

    List<ProductResponse> getProductsByShopId(Long shopId);

    ProductResponse createProduct(Long userId, ProductRequest productRequest);

    List<ProductResponse> getProductsByOwnerId(Long userId);

    ProductResponse getProductByOwnerIdAndId(Long userId, Long productId);

    ProductResponse updateProduct(Long userId, Long productId, ProductRequest productRequest);

    void deleteProduct(Long userId, Long productId);
}
