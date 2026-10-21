package com.example.demo.promotion.service;

import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import java.util.List;
import java.util.Map;

public interface PlatformVoucherService {
    List<PlatformVoucherSummaryResponse> getPlatformVouchers();

    PlatformVoucherDetailResponse getPlatformVoucher(Long voucherId);

    PlatformVoucher getPlatformVoucherEntity(Long voucherId);
    Map<Long, Long> getRedemptionCounts(List<Long> voucherIds);
}
