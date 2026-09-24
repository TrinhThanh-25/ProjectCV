package com.example.demo.catalog.controller;

import com.example.demo.catalog.dto.request.ProductRequest;
import com.example.demo.catalog.dto.response.ProductResponse;
import com.example.demo.catalog.service.ProductService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/shop/products")
public class MyShopProductController {
    private final ProductService productService;

    public MyShopProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    public ResponseEntity<ProductResponse> createProduct(
            @Valid @RequestBody ProductRequest productRequest) {
        Long userId = null;
        ProductResponse response = productService.createProduct(userId, productRequest);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<ProductResponse>> getProducts() {
        Long userId = null;
        List<ProductResponse> responses = productService.getProductsByOwnerId(userId);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ProductResponse> getProductById(@PathVariable Long productId) {
        Long userId = null;
        ProductResponse response = productService.getProductByOwnerIdAndId(userId, productId);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{productId}")
    public ResponseEntity<ProductResponse> updateProduct(
            @PathVariable Long productId,
            @Valid @RequestBody ProductRequest productRequest) {
        Long userId = null;
        ProductResponse response = productService.updateProduct(userId, productId, productRequest);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long productId) {
        Long userId = null;
        productService.deleteProduct(userId, productId);
        return ResponseEntity.noContent().build();
    }
}
