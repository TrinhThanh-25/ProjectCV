package com.example.demo.promotion.converter;

import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.util.VoucherUtils;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class PlatformVoucherConverter {

    public PlatformVoucherSummaryResponse toSummaryResponse(
        PlatformVoucher platformVoucher,
        long usedCount
    ) {
        return PlatformVoucherSummaryResponse.builder()
            .id(platformVoucher.getId())
            .title(platformVoucher.getTitle())
            .validFrom(platformVoucher.getValidFrom())
            .validUntil(platformVoucher.getValidUntil())
            .remainingSeconds(
                VoucherUtils.getRemainingSeconds(
                    platformVoucher.getValidFrom(),
                    platformVoucher.getValidUntil()
                )
            )
            .quantity(null)
            .available(isAvailable(platformVoucher, usedCount))
            .build();
    }

    public List<PlatformVoucherSummaryResponse> toSummaryResponseList(
        List<PlatformVoucher> platformVouchers,
        Map<Long, Long> usedCounts
    ) {
        return platformVouchers
            .stream()
            .map(voucher ->
                toSummaryResponse(voucher, usedCounts.getOrDefault(voucher.getId(), 0L))
            )
            .toList();
    }

    public PlatformVoucherDetailResponse toDetailResponse(
        PlatformVoucher platformVoucher,
        long usedCount
    ) {
        return PlatformVoucherDetailResponse.builder()
            .id(platformVoucher.getId())
            .title(platformVoucher.getTitle())
            .description(platformVoucher.getDescription())
            .voucherCode(platformVoucher.getVoucherCode())
            .discountType(platformVoucher.getDiscountType())
            .discountValue(platformVoucher.getDiscountValue())
            .minimumSpend(platformVoucher.getMinimumSpend())
            .maximumDiscount(platformVoucher.getMaximumDiscount())
            .validFrom(platformVoucher.getValidFrom())
            .validUntil(platformVoucher.getValidUntil())
            .remainingSeconds(
                VoucherUtils.getRemainingSeconds(
                    platformVoucher.getValidFrom(),
                    platformVoucher.getValidUntil()
                )
            )
            .usageLimit(platformVoucher.getUsageLimit())
            .quantity(null)
            .available(isAvailable(platformVoucher, usedCount))
            .build();
    }

    private boolean isAvailable(PlatformVoucher voucher, long usedCount) {
        if (!VoucherUtils.isActive(voucher.getValidFrom(), voucher.getValidUntil())) {
            return false;
        }
        if (voucher.getUsageLimit() == null) {
            return true;
        }
        return VoucherUtils.hasRemainingUsage(voucher.getUsageLimit(), usedCount);
    }
}
