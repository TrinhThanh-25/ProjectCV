package com.example.demo.promotion.controller;

import com.example.demo.common.pagination.PaginationSupport;
import com.example.demo.common.response.PageResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.service.PlatformVoucherService;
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
@RequestMapping("/api/platform-vouchers")
public class VoucherController {

    private static final Map<String, String> SORT_FIELDS = Map.of(
        "id", "id", "title", "title", "validFrom", "validFrom", "validUntil", "validUntil",
        "discountValue", "discountValue"
    );

    private final PlatformVoucherService platformVoucherService;

    public VoucherController(PlatformVoucherService platformVoucherService) {
        this.platformVoucherService = platformVoucherService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<PlatformVoucherSummaryResponse>> getPlatformVouchers(
        @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable,
        @RequestParam MultiValueMap<String, String> parameters
    ) {
        PageResponse<PlatformVoucherSummaryResponse> platformVoucherResponses =
            platformVoucherService.getPlatformVouchers(PaginationSupport.prepare(pageable, SORT_FIELDS, parameters));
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
