package com.example.demo.promotion.service;

import com.example.demo.common.response.PageResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import java.util.Optional;
import org.springframework.data.domain.Pageable;

public interface UserPlatformVoucherService {
    UserPlatformVoucher getUserPlatformVoucherEntityForUpdate(Long userId, Long voucherId);

    PageResponse<PlatformVoucherSummaryResponse> getPlatformVouchers(Long userId, Pageable pageable);

    PlatformVoucherDetailResponse getPlatformVoucher(Long userId, Long voucherId);

    UserPlatformVoucher getUserPlatformVoucherEntity(Long userId, Long voucherId);

    void consumeUserPlatformVoucher(UserPlatformVoucher allocation);
    Optional<UserPlatformVoucher> getUserPlatformVoucherAllocationEntity(
        Long userId,
        Long voucherId
    );
}
