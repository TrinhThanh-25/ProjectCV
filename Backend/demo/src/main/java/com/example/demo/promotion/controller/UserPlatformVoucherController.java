package com.example.demo.promotion.controller;

import com.example.demo.auth.util.JwtUtils;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.service.UserPlatformVoucherService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/platform-vouchers")
@PreAuthorize("hasAuthority('PLATFORM_VOUCHER_READ')")
public class UserPlatformVoucherController {

    private final UserPlatformVoucherService userPlatformVoucherService;

    public UserPlatformVoucherController(UserPlatformVoucherService userPlatformVoucherService) {
        this.userPlatformVoucherService = userPlatformVoucherService;
    }

    @GetMapping
    public ResponseEntity<List<PlatformVoucherSummaryResponse>> getPlatformVouchers(
        @AuthenticationPrincipal Jwt jwt
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        List<PlatformVoucherSummaryResponse> responses =
            userPlatformVoucherService.getPlatformVouchers(userId);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{voucherId}")
    public ResponseEntity<PlatformVoucherDetailResponse> getPlatformVoucher(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long voucherId
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        PlatformVoucherDetailResponse response = userPlatformVoucherService.getPlatformVoucher(
            userId,
            voucherId
        );
        return ResponseEntity.ok(response);
    }
}
