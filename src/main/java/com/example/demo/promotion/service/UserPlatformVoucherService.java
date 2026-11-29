package com.example.demo.promotion.service;

import com.example.demo.common.response.PageResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import java.util.Optional;
import org.springframework.data.domain.Pageable;

public interface UserPlatformVoucherService {
    com.example.demo.common.response.PageResponse<com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse> getFilteredVouchers(Long userId, Long shopId, org.springframework.data.domain.Pageable pageable, com.example.demo.promotion.dto.request.VoucherFilter filter);

    UserPlatformVoucher getUserPlatformVoucherEntityForUpdate(Long userId, Long voucherId);

    PageResponse<PlatformVoucherSummaryResponse> getPlatformVouchers(Long userId, Pageable pageable);

    UserPlatformVoucher getUserPlatformVoucherEntity(Long userId, Long voucherId);

    void consumeUserPlatformVoucher(UserPlatformVoucher allocation);
    Optional<UserPlatformVoucher> getUserPlatformVoucherAllocationEntity(
        Long userId,
        Long voucherId
    );
}
