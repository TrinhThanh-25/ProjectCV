package com.example.demo.shop.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.catalog.dto.response.ProductResponse;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.service.ShopService;

@RestController
@RequestMapping("/api/shops")
public class ShopController {
    private final ShopService shopService;
    private final ProductService productService;

    public ShopController(ShopService shopService, ProductService productService) {
        this.shopService = shopService;
        this.productService = productService;
    }

    @GetMapping("/{shopId}")
    public ResponseEntity<ShopResponse> getShopById(@PathVariable Long shopId) {
        Long userId = null;
        ShopResponse shopResponse = shopService.getShopById(userId, shopId);
        return ResponseEntity.ok(shopResponse);
    }

    @GetMapping("/{shopId}/products") //TODO: Add pagination and filtering
    public ResponseEntity<List<ProductResponse>> getShopProducts(@PathVariable Long shopId) {
        List<ProductResponse> productResponses = productService.getProductsByShopId(shopId);
        return ResponseEntity.ok(productResponses);
    }
}
