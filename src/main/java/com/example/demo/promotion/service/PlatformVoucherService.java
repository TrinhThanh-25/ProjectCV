package com.example.demo.promotion.service;

import com.example.demo.common.response.PageResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;

public interface PlatformVoucherService {
    com.example.demo.common.response.PageResponse<com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse> getFilteredVouchers(Long userId, Long shopId, org.springframework.data.domain.Pageable pageable, com.example.demo.promotion.dto.request.VoucherFilter filter);

    PlatformVoucher getPlatformVoucherEntityForUpdate(Long voucherId);

    PageResponse<PlatformVoucherSummaryResponse> getPlatformVouchers(Pageable pageable);

    PlatformVoucherDetailResponse getPlatformVoucher(Long voucherId);

    PlatformVoucher getPlatformVoucherEntity(Long voucherId);
    Map<Long, Long> getRedemptionCounts(List<Long> voucherIds);
}
