package com.example.demo.promotion.converter;

import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.util.VoucherUtils;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ShopVoucherConverter {

    public ShopVoucherSummaryResponse toSummaryResponse(ShopVoucher shopVoucher, long usedCount) {
        return ShopVoucherSummaryResponse.builder()
            .id(shopVoucher.getId())
            .title(shopVoucher.getTitle())
            .validFrom(shopVoucher.getValidFrom())
            .validUntil(shopVoucher.getValidUntil())
            .remainingSeconds(
                VoucherUtils.getRemainingSeconds(
                    shopVoucher.getValidFrom(),
                    shopVoucher.getValidUntil()
                )
            )
            .available(isAvailable(shopVoucher, usedCount))
            .build();
    }

    public List<ShopVoucherSummaryResponse> toSummaryResponseList(
        List<ShopVoucher> shopVouchers,
        Map<Long, Long> usedCounts
    ) {
        return shopVouchers
            .stream()
            .map(voucher ->
                toSummaryResponse(voucher, usedCounts.getOrDefault(voucher.getId(), 0L))
            )
            .toList();
    }

    public ShopVoucherDetailResponse toDetailResponse(ShopVoucher shopVoucher, long usedCount) {
        return ShopVoucherDetailResponse.builder()
            .id(shopVoucher.getId())
            .shopId(shopVoucher.getShop().getId())
            .title(shopVoucher.getTitle())
            .description(shopVoucher.getDescription())
            .voucherCode(shopVoucher.getVoucherCode())
            .discountType(shopVoucher.getDiscountType())
            .discountValue(shopVoucher.getDiscountValue())
            .minimumSpend(shopVoucher.getMinimumSpend())
            .maximumDiscount(shopVoucher.getMaximumDiscount())
            .validFrom(shopVoucher.getValidFrom())
            .validUntil(shopVoucher.getValidUntil())
            .remainingSeconds(
                VoucherUtils.getRemainingSeconds(
                    shopVoucher.getValidFrom(),
                    shopVoucher.getValidUntil()
                )
            )
            .usageLimit(shopVoucher.getUsageLimit())
            .remainingUsage(calculateRemainingUsage(shopVoucher, usedCount))
            .available(isAvailable(shopVoucher, usedCount))
            .build();
    }

    private Integer calculateRemainingUsage(ShopVoucher shopVoucher, long usedCount) {
        if (shopVoucher.getUsageLimit() == null) {
            return null;
        }
        return (int) Math.max((long) shopVoucher.getUsageLimit() - usedCount, 0L);
    }

    private boolean isAvailable(ShopVoucher shopVoucher, long usedCount) {
        Integer remainingUsage = calculateRemainingUsage(shopVoucher, usedCount);
        return (
            VoucherUtils.isActive(shopVoucher.getValidFrom(), shopVoucher.getValidUntil()) &&
            VoucherUtils.hasRemainingUsage(remainingUsage)
        );
    }
}
