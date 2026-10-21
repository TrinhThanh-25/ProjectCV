package com.example.demo.shop.controller;

import com.example.demo.auth.util.JwtUtils;
import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.service.ShopService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
    public ResponseEntity<ShopResponse> getShop(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long shopId
    ) {
        Long userId = jwt == null ? null : JwtUtils.getUserId(jwt);
        ShopResponse shopResponse = shopService.getShop(userId, shopId);
        return ResponseEntity.ok(shopResponse);
    }

    @GetMapping("/{shopId}/products")
    public ResponseEntity<List<ProductCardResponse>> getShopProducts(@PathVariable Long shopId) {
        List<ProductCardResponse> productResponses = productService.getProductsForShop(shopId);
        return ResponseEntity.ok(productResponses);
    }
}
