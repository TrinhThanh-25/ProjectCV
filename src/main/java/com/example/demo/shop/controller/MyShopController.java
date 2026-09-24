package com.example.demo.shop.controller;

import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.shop.dto.request.ShopRequest;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.service.ShopService;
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
@RequestMapping("/api/me/shop")
public class MyShopController {
    private final ShopService shopService;

    public MyShopController(ShopService shopService) {
        this.shopService = shopService;
    }

    @PostMapping
    public ResponseEntity<ShopResponse> createShop(@Valid @RequestBody ShopRequest shopRequest) {
        Long userId = null;
        ShopResponse response = shopService.createShop(userId, shopRequest);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<ShopResponse> getShop() {
        Long userId = null;
        ShopResponse response = shopService.getShopByOwnerId(userId);
        return ResponseEntity.ok(response);
    }

    @PutMapping
    public ResponseEntity<ShopResponse> updateShop(@Valid @RequestBody ShopRequest shopRequest) {
        Long userId = null;
        ShopResponse response = shopService.updateShop(userId, shopRequest);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteShop() {
        Long userId = null;
        shopService.deleteShop(userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/orders")
    public ResponseEntity<List<OrderResponse>> getOrders() {
        Long userId = null;
        List<OrderResponse> responses = shopService.getShopOrders(userId);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/orders/{orderId}")
    public ResponseEntity<OrderResponse> getOrderById(@PathVariable Long orderId) {
        Long userId = null;
        OrderResponse response = shopService.getShopOrderById(userId, orderId);
        return ResponseEntity.ok(response);
    }
}
