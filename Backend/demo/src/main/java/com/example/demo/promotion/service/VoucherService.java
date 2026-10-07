package com.example.demo.promotion.service;

import java.math.BigDecimal;
import java.util.List;

import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.ShopVoucher;

public interface VoucherService {
    List<PlatformVoucherSummaryResponse> getUserPlatformVouchers(Long userId);

    PlatformVoucherDetailResponse getPlatformVoucherForUser(Long userId, Long voucherId);

    List<ShopVoucherSummaryResponse> getShopVouchers(Long shopId);

    ShopVoucherDetailResponse getShopVoucher(Long shopId, Long voucherId);

    List<PlatformVoucherSummaryResponse> getPlatformVouchers();

    PlatformVoucherDetailResponse getPlatformVoucher(Long voucherId);

    ShopVoucher getApplicableShopVoucher(Long shopId, Long voucherId);

    PlatformVoucher getAvailablePlatformVoucher(Long userId, Long voucherId);

    void validatePlatformVoucherMinimumSpend(PlatformVoucher voucher, BigDecimal eligibleTotal);

    BigDecimal calculateDiscount(ShopVoucher voucher, BigDecimal subtotal);

    BigDecimal calculateDiscount(PlatformVoucher voucher, BigDecimal subtotal);

}
