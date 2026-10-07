package com.example.demo.admin.controller;

import com.example.demo.admin.service.AdminProductService;
import com.example.demo.catalog.dto.response.ProductResponse;
import com.example.demo.catalog.enums.ProductStatus;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/products")
@PreAuthorize("hasRole('ADMIN')")
public class AdminProductController {
    private final AdminProductService adminProductService;

    public AdminProductController(AdminProductService adminProductService) {
        this.adminProductService = adminProductService;
    }

    @GetMapping
    public ResponseEntity<List<ProductResponse>> getProducts() {
        return null;
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ProductResponse> getProduct(@PathVariable Long productId) {
        return null;
    }

    @PutMapping("/{productId}/status/{productStatus}")
    public ResponseEntity<ProductResponse> updateProductStatus(
            @PathVariable Long productId,
            @PathVariable ProductStatus productStatus) {
        return null;
    }
}
