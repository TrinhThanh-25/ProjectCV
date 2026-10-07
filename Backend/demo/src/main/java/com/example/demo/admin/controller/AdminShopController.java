package com.example.demo.admin.controller;

import com.example.demo.admin.service.AdminShopService;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/shops")
@PreAuthorize("hasRole('ADMIN')")
public class AdminShopController {
    private final AdminShopService adminShopService;

    public AdminShopController(AdminShopService adminShopService) {
        this.adminShopService = adminShopService;
    }

    @GetMapping
    public ResponseEntity<List<ShopResponse>> getShops() {
        return null;
    }

    @GetMapping("/{shopId}")
    public ResponseEntity<ShopResponse> getShop(@PathVariable Long shopId) {
        return null;
    }

    @PutMapping("/{shopId}/status/{shopStatus}")
    public ResponseEntity<ShopResponse> updateShopStatus(
            @PathVariable Long shopId,
            @PathVariable ShopStatus shopStatus) {
        return null;
    }
}
