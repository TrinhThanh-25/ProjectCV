package com.example.demo.admin.controller;

import com.example.demo.admin.service.AdminPlatformVoucherService;
import com.example.demo.promotion.dto.request.PlatformVoucherRequest;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/platform-vouchers")
@PreAuthorize("hasRole('ADMIN')")
public class AdminPlatformVoucherController {
    private final AdminPlatformVoucherService adminPlatformVoucherService;

    public AdminPlatformVoucherController(AdminPlatformVoucherService adminPlatformVoucherService) {
        this.adminPlatformVoucherService = adminPlatformVoucherService;
    }

    @PostMapping
    public ResponseEntity<PlatformVoucherDetailResponse> createPlatformVoucher(
            @Valid @RequestBody PlatformVoucherRequest platformVoucherRequest) {
        return null;
    }

    @GetMapping
    public ResponseEntity<List<PlatformVoucherDetailResponse>> getPlatformVouchers() {
        return null;
    }

    @GetMapping("/{voucherId}")
    public ResponseEntity<PlatformVoucherDetailResponse> getPlatformVoucher(
            @PathVariable Long voucherId) {
        return null;
    }

    @PutMapping("/{voucherId}")
    public ResponseEntity<PlatformVoucherDetailResponse> updatePlatformVoucher(
            @PathVariable Long voucherId,
            @Valid @RequestBody PlatformVoucherRequest platformVoucherRequest) {
        return null;
    }

    @DeleteMapping("/{voucherId}")
    public ResponseEntity<Void> deletePlatformVoucher(@PathVariable Long voucherId) {
        return null;
    }

}
