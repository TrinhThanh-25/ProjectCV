package com.example.demo.catalog.service;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.Product;
import java.util.List;

public interface ProductService {
    List<ProductCardResponse> getProductsForShop(Long shopId);
    List<ProductCardResponse> getProducts();
    ProductDetailResponse getProduct(Long productId);
    Product getProductEntity(Long productId);
    ProductCardResponse getProductCard(Product product);
    List<ProductCardResponse> getProductCards(List<Product> products);
    List<ProductVariantResponse> getProductVariants(Long productId);
}
