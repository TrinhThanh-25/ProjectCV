package com.example.demo.catalog.controller;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.common.pagination.PaginationSupport;
import com.example.demo.common.response.PageResponse;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private static final Map<String, String> SORT_FIELDS = Map.of("id", "id", "productName", "productName");

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<ProductCardResponse>> getProducts(
        @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable,
        @RequestParam MultiValueMap<String, String> parameters
    ) {
        PageResponse<ProductCardResponse> products = productService.getProducts(PaginationSupport.prepare(pageable, SORT_FIELDS, parameters));
        return ResponseEntity.ok(products);
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ProductDetailResponse> getProduct(@PathVariable Long productId) {
        ProductDetailResponse product = productService.getProduct(productId);
        return ResponseEntity.ok(product);
    }

    @GetMapping("/{productId}/variants")
    public ResponseEntity<List<ProductVariantResponse>> getProductVariants(
        @PathVariable Long productId
    ) {
        List<ProductVariantResponse> variants = productService.getProductVariants(productId);
        return ResponseEntity.ok(variants);
    }
}
