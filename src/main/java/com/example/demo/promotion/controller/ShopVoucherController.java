package com.example.demo.promotion.controller;

import com.example.demo.common.pagination.PaginationSupport;
import com.example.demo.common.response.PageResponse;
import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.service.ShopVoucherService;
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
@RequestMapping("/api/shops/{shopId}/vouchers")
public class ShopVoucherController {

    private static final Map<String, String> SORT_FIELDS = Map.of(
        "id", "id", "title", "title", "validFrom", "validFrom", "validUntil", "validUntil",
        "discountValue", "discountValue"
    );

    private final ShopVoucherService shopVoucherService;

    public ShopVoucherController(ShopVoucherService shopVoucherService) {
        this.shopVoucherService = shopVoucherService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<ShopVoucherSummaryResponse>> getShopVouchers(
        @PathVariable Long shopId,
        @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable,
        @RequestParam MultiValueMap<String, String> parameters
    ) {
        PageResponse<ShopVoucherSummaryResponse> shopVoucherResponses = shopVoucherService.getShopVouchers(
            shopId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters)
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
