package com.example.demo.catalog.controller;

import com.example.demo.catalog.dto.response.CategoryResponse;
import com.example.demo.catalog.dto.response.ProductImageResponse;
import com.example.demo.catalog.dto.response.ProductResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.service.ProductService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<List<ProductResponse>> getProducts() {
        List<ProductResponse> products = productService.getAllProducts();
        return ResponseEntity.ok(products);
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ProductResponse> getProductById(@PathVariable Long productId) {
        ProductResponse product = productService.getProductById(productId);
        return ResponseEntity.ok(product);
    }

    @GetMapping("/{productId}/category")
    public ResponseEntity<CategoryResponse> getProductCategory(@PathVariable Long productId) {
        CategoryResponse category = productService.getProductCategory(productId);
        return ResponseEntity.ok(category);
    }

    @GetMapping("/{productId}/variants")
    public ResponseEntity<List<ProductVariantResponse>> getProductVariants(
            @PathVariable Long productId) {
        List<ProductVariantResponse> variants = productService.getProductVariants(productId);
        return ResponseEntity.ok(variants);
    }

    @GetMapping("/{productId}/images")
    public ResponseEntity<List<ProductImageResponse>> getProductImages(
            @PathVariable Long productId) {
        List<ProductImageResponse> images = productService.getProductImages(productId);
        return ResponseEntity.ok(images);
    }
}
