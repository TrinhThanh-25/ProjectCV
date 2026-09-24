package com.example.demo.promotion.controller;

import com.example.demo.promotion.dto.response.UserPlatformVoucherResponse;
import com.example.demo.promotion.service.VoucherService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/platform-vouchers")
public class UserPlatformVoucherController {
    private final VoucherService voucherService;

    public UserPlatformVoucherController(VoucherService voucherService) {
        this.voucherService = voucherService;
    }

    @GetMapping
    public ResponseEntity<List<UserPlatformVoucherResponse>> getPlatformVouchers() {
        Long userId = null;
        List<UserPlatformVoucherResponse> responses =
                voucherService.getUserPlatformVouchers(userId);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{allocationId}")
    public ResponseEntity<UserPlatformVoucherResponse> getPlatformVoucherById(
            @PathVariable Long allocationId) {
        Long userId = null;
        UserPlatformVoucherResponse response =
                voucherService.getUserPlatformVoucherById(userId, allocationId);
        return ResponseEntity.ok(response);
    }

}
