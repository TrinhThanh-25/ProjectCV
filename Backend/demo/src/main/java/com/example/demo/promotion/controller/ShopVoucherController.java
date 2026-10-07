package com.example.demo.promotion.controller;

import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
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
    public ResponseEntity<List<ShopVoucherSummaryResponse>> getShopVouchers(
            @PathVariable Long shopId) {
        List<ShopVoucherSummaryResponse> shopVoucherResponses =
                voucherService.getShopVouchers(shopId);
        return ResponseEntity.ok(shopVoucherResponses);
    }

    @GetMapping("/{voucherId}")
    public ResponseEntity<ShopVoucherDetailResponse> getShopVoucher(
            @PathVariable Long shopId,
            @PathVariable Long voucherId) {
        ShopVoucherDetailResponse shopVoucherResponse =
                voucherService.getShopVoucher(shopId, voucherId);
        return ResponseEntity.ok(shopVoucherResponse);
    }
}
