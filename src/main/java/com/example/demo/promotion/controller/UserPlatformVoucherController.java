package com.example.demo.promotion.controller;

import com.example.demo.auth.util.JwtUtils;
import com.example.demo.common.pagination.PaginationSupport;
import com.example.demo.common.response.PageResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.service.UserPlatformVoucherService;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestParam;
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

    private static final Map<String, String> SORT_FIELDS = Map.of(
        "id", "platformVoucher.id", "title", "platformVoucher.title", "validUntil", "platformVoucher.validUntil",
        "validFrom", "platformVoucher.validFrom", "quantity", "quantity"
    );

    private final UserPlatformVoucherService userPlatformVoucherService;

    public UserPlatformVoucherController(UserPlatformVoucherService userPlatformVoucherService) {
        this.userPlatformVoucherService = userPlatformVoucherService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<PlatformVoucherSummaryResponse>> getPlatformVouchers(
        @AuthenticationPrincipal Jwt jwt,
        @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable,
        @RequestParam MultiValueMap<String, String> parameters
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        PageResponse<PlatformVoucherSummaryResponse> responses =
            userPlatformVoucherService.getPlatformVouchers(userId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters));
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
