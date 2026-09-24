package com.example.demo.promotion.controller;

import com.example.demo.promotion.dto.request.PlatformVoucherRequest;
import com.example.demo.promotion.dto.response.PlatformVoucherRedemptionResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherResponse;
import com.example.demo.promotion.dto.response.UserPlatformVoucherResponse;
import com.example.demo.promotion.service.VoucherService;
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
@RequestMapping("/api/platform-vouchers")
public class VoucherController {
    private final VoucherService voucherService;

    public VoucherController(VoucherService voucherService) {
        this.voucherService = voucherService;
    }

    @PostMapping
    public ResponseEntity<PlatformVoucherResponse> createPlatformVoucher(
            @Valid @RequestBody PlatformVoucherRequest platformVoucherRequest) {
        PlatformVoucherResponse platformVoucherResponse =
                voucherService.createPlatformVoucher(platformVoucherRequest);
        return ResponseEntity.ok(platformVoucherResponse);
    }

    @GetMapping
    public ResponseEntity<List<PlatformVoucherResponse>> getPlatformVouchers() {
        List<PlatformVoucherResponse> platformVoucherResponses =
                voucherService.getPlatformVouchers();
        return ResponseEntity.ok(platformVoucherResponses);
    }

    @GetMapping("/{voucherId}")
    public ResponseEntity<PlatformVoucherResponse> getPlatformVoucherById(
            @PathVariable Long voucherId) {
        PlatformVoucherResponse platformVoucherResponse =
                voucherService.getPlatformVoucherById(voucherId);
        return ResponseEntity.ok(platformVoucherResponse);
    }

    @PutMapping("/{voucherId}")
    public ResponseEntity<PlatformVoucherResponse> updatePlatformVoucher(
            @PathVariable Long voucherId,
            @Valid @RequestBody PlatformVoucherRequest platformVoucherRequest) {
        PlatformVoucherResponse platformVoucherResponse =
                voucherService.updatePlatformVoucher(
                        voucherId,
                        platformVoucherRequest
                );
        return ResponseEntity.ok(platformVoucherResponse);
    }

    @DeleteMapping("/{voucherId}")
    public ResponseEntity<Void> deletePlatformVoucher(@PathVariable Long voucherId) {
        voucherService.deletePlatformVoucher(voucherId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{voucherId}/allocations")
    public ResponseEntity<List<UserPlatformVoucherResponse>> getPlatformVoucherAllocations(
            @PathVariable Long voucherId) {
        List<UserPlatformVoucherResponse> userPlatformVoucherResponses =
                voucherService.getPlatformVoucherAllocations(voucherId);
        return ResponseEntity.ok(userPlatformVoucherResponses);
    }

    @GetMapping("/{voucherId}/redemptions")
    public ResponseEntity<List<PlatformVoucherRedemptionResponse>> getPlatformVoucherRedemptions(
            @PathVariable Long voucherId) {
        List<PlatformVoucherRedemptionResponse> platformVoucherRedemptionResponses =
                voucherService.getPlatformVoucherRedemptions(voucherId);
        return ResponseEntity.ok(platformVoucherRedemptionResponses);
    }
}
