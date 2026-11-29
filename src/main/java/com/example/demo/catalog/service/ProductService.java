package com.example.demo.catalog.service;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.Product;
import com.example.demo.common.response.PageResponse;
import java.util.List;
import org.springframework.data.domain.Pageable;

public interface ProductService {
    PageResponse<ProductCardResponse> getProductsForShop(Long shopId, Pageable pageable);
    PageResponse<ProductCardResponse> getProducts(Pageable pageable);
    PageResponse<ProductCardResponse> getProducts(Pageable pageable, com.example.demo.catalog.dto.request.ProductFilter filter);
    PageResponse<ProductCardResponse> getProductsForShop(Long shopId, Pageable pageable, com.example.demo.catalog.dto.request.ProductFilter filter);
    ProductDetailResponse getProduct(Long productId);
    Product getProductEntity(Long productId);
    ProductCardResponse getProductCard(Product product);
    List<ProductCardResponse> getProductCards(List<Product> products);
    List<ProductVariantResponse> getProductVariants(Long productId);
}
