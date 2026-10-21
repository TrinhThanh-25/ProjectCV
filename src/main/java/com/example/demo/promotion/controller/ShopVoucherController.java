package com.example.demo.promotion.controller;

import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.service.ShopVoucherService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/shops/{shopId}/vouchers")
public class ShopVoucherController {

    private final ShopVoucherService shopVoucherService;

    public ShopVoucherController(ShopVoucherService shopVoucherService) {
        this.shopVoucherService = shopVoucherService;
    }

    @GetMapping
    public ResponseEntity<List<ShopVoucherSummaryResponse>> getShopVouchers(
        @PathVariable Long shopId
    ) {
        List<ShopVoucherSummaryResponse> shopVoucherResponses = shopVoucherService.getShopVouchers(
            shopId
        );
        return ResponseEntity.ok(shopVoucherResponses);
    }

    @GetMapping("/{voucherId}")
    public ResponseEntity<ShopVoucherDetailResponse> getShopVoucher(
        @PathVariable Long shopId,
        @PathVariable Long voucherId
    ) {
        ShopVoucherDetailResponse shopVoucherResponse = shopVoucherService.getShopVoucher(
            shopId,
            voucherId
        );
        return ResponseEntity.ok(shopVoucherResponse);
    }
}
