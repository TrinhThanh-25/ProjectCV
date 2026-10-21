package com.example.demo.promotion.controller;

import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.service.PlatformVoucherService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/platform-vouchers")
public class VoucherController {

    private final PlatformVoucherService platformVoucherService;

    public VoucherController(PlatformVoucherService platformVoucherService) {
        this.platformVoucherService = platformVoucherService;
    }

    @GetMapping
    public ResponseEntity<List<PlatformVoucherSummaryResponse>> getPlatformVouchers() {
        List<PlatformVoucherSummaryResponse> platformVoucherResponses =
            platformVoucherService.getPlatformVouchers();
        return ResponseEntity.ok(platformVoucherResponses);
    }

    @GetMapping("/{voucherId}")
    public ResponseEntity<PlatformVoucherDetailResponse> getPlatformVoucher(
        @PathVariable Long voucherId
    ) {
        PlatformVoucherDetailResponse platformVoucherResponse =
            platformVoucherService.getPlatformVoucher(voucherId);
        return ResponseEntity.ok(platformVoucherResponse);
    }
}
