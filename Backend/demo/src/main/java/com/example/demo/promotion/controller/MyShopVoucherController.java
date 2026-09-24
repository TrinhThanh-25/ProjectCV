package com.example.demo.promotion.controller;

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

import com.example.demo.promotion.dto.request.ShopVoucherRequest;
import com.example.demo.promotion.dto.response.ShopVoucherRedemptionResponse;
import com.example.demo.promotion.dto.response.ShopVoucherResponse;
import com.example.demo.promotion.service.VoucherService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/me/shop/vouchers")
public class MyShopVoucherController {
    private final VoucherService voucherService;

    public MyShopVoucherController(VoucherService voucherService) {
        this.voucherService = voucherService;
    }

    @PostMapping
    public ResponseEntity<ShopVoucherResponse> createVoucher(
            @Valid @RequestBody ShopVoucherRequest shopVoucherRequest) {
        Long userId = null;
        ShopVoucherResponse response = voucherService.createShopVoucher(userId, shopVoucherRequest);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<ShopVoucherResponse>> getVouchers() {
        Long userId = null;
        List<ShopVoucherResponse> responses = voucherService.getShopVouchersByOwnerId(userId);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{voucherId}")
    public ResponseEntity<ShopVoucherResponse> getVoucherById(@PathVariable Long voucherId) {
        Long userId = null;
        ShopVoucherResponse response = voucherService.getShopVoucherByOwnerIdAndId(userId, voucherId);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{voucherId}")
    public ResponseEntity<ShopVoucherResponse> updateVoucher(
            @PathVariable Long voucherId,
            @Valid @RequestBody ShopVoucherRequest shopVoucherRequest) {
        Long userId = null;
        ShopVoucherResponse response =
                voucherService.updateShopVoucher(userId, voucherId, shopVoucherRequest);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{voucherId}")
    public ResponseEntity<Void> deleteVoucher(@PathVariable Long voucherId) {
        Long userId = null;
        voucherService.deleteShopVoucher(userId, voucherId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{voucherId}/redemptions")
    public ResponseEntity<List<ShopVoucherRedemptionResponse>> getVoucherRedemptions(
            @PathVariable Long voucherId) {
        Long userId = null;
        List<ShopVoucherRedemptionResponse> responses =
                voucherService.getShopVoucherRedemptions(userId, voucherId);
        return ResponseEntity.ok(responses);
    }
}
