package com.example.demo.promotion.converter;

import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserPlatformVoucherConverter {

    private final PlatformVoucherConverter platformVoucherConverter;

    public PlatformVoucherSummaryResponse toSummaryResponse(
        UserPlatformVoucher allocation,
        long usedCount
    ) {
        PlatformVoucherSummaryResponse response = platformVoucherConverter.toSummaryResponse(
            allocation.getPlatformVoucher(),
            usedCount
        );
        return response
            .toBuilder()
            .quantity(allocation.getQuantity())
            .available(
                Boolean.TRUE.equals(response.getAvailable()) && hasAvailableQuantity(allocation)
            )
            .build();
    }

    public List<PlatformVoucherSummaryResponse> toSummaryResponseList(
        List<UserPlatformVoucher> allocations,
        Map<Long, Long> usedCounts
    ) {
        return allocations
            .stream()
            .map(allocation ->
                toSummaryResponse(
                    allocation,
                    usedCounts.getOrDefault(allocation.getPlatformVoucher().getId(), 0L)
                )
            )
            .toList();
    }

    public PlatformVoucherDetailResponse toDetailResponse(
        UserPlatformVoucher allocation,
        long usedCount
    ) {
        PlatformVoucherDetailResponse response = platformVoucherConverter.toDetailResponse(
            allocation.getPlatformVoucher(),
            usedCount
        );
        return response
            .toBuilder()
            .quantity(allocation.getQuantity())
            .available(
                Boolean.TRUE.equals(response.getAvailable()) && hasAvailableQuantity(allocation)
            )
            .build();
    }

    private boolean hasAvailableQuantity(UserPlatformVoucher allocation) {
        return allocation.getQuantity() != null && allocation.getQuantity() > 0;
    }
}
