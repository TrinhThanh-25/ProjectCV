package com.example.demo.promotion.controller;

import com.example.demo.promotion.dto.response.ShopVoucherResponse;
import com.example.demo.promotion.service.VoucherService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/shops/{shopId}/vouchers")
public class ShopVoucherController {
    private final VoucherService voucherService;

    public ShopVoucherController(VoucherService voucherService) {
        this.voucherService = voucherService;
    }

    @GetMapping
    public ResponseEntity<List<ShopVoucherResponse>> getShopVouchers(@PathVariable Long shopId) {
        List<ShopVoucherResponse> shopVoucherResponses = voucherService.getShopVouchers(shopId);
        return ResponseEntity.ok(shopVoucherResponses);
    }

    @GetMapping("/{voucherId}")
    public ResponseEntity<ShopVoucherResponse> getShopVoucherById(
            @PathVariable Long shopId,
            @PathVariable Long voucherId) {
        ShopVoucherResponse shopVoucherResponse =
                voucherService.getShopVoucherById(shopId, voucherId);
        return ResponseEntity.ok(shopVoucherResponse);
    }
}
