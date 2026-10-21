package com.example.demo.promotion.service;

import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import java.util.List;
import java.util.Optional;

public interface UserPlatformVoucherService {
    List<PlatformVoucherSummaryResponse> getPlatformVouchers(Long userId);

    PlatformVoucherDetailResponse getPlatformVoucher(Long userId, Long voucherId);

    UserPlatformVoucher getUserPlatformVoucherEntity(Long userId, Long voucherId);

    void consumeUserPlatformVoucher(UserPlatformVoucher allocation);
    Optional<UserPlatformVoucher> getUserPlatformVoucherAllocationEntity(
        Long userId,
        Long voucherId
    );
}
