package com.example.demo.promotion.service;

import com.example.demo.common.response.PageResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;

public interface PlatformVoucherService {
    PlatformVoucher getPlatformVoucherEntityForUpdate(Long voucherId);

    PageResponse<PlatformVoucherSummaryResponse> getPlatformVouchers(Pageable pageable);

    PlatformVoucherDetailResponse getPlatformVoucher(Long voucherId);

    PlatformVoucher getPlatformVoucherEntity(Long voucherId);
    Map<Long, Long> getRedemptionCounts(List<Long> voucherIds);
}
