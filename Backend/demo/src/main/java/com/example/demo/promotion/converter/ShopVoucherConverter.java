package com.example.demo.promotion.converter;

import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.enums.RedemptionStatus;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ShopVoucherConverter {

    public ShopVoucherSummaryResponse toSummaryResponse(ShopVoucher shopVoucher) {
        ShopVoucherSummaryResponse response = new ShopVoucherSummaryResponse();
        response.setId(shopVoucher.getId());
        response.setTitle(shopVoucher.getTitle());
        response.setValidFrom(shopVoucher.getValidFrom());
        response.setValidUntil(shopVoucher.getValidUntil());
        response.setRemainingSeconds(calculateRemainingSeconds(
                shopVoucher.getValidFrom(),
                shopVoucher.getValidUntil()
        ));
        response.setAvailable(isAvailable(shopVoucher));
        return response;
    }

    public List<ShopVoucherSummaryResponse> toSummaryResponseList(
            List<ShopVoucher> shopVouchers) {
        return shopVouchers.stream().map(this::toSummaryResponse).toList();
    }

    public ShopVoucherDetailResponse toDetailResponse(ShopVoucher shopVoucher) {
        ShopVoucherDetailResponse response = new ShopVoucherDetailResponse();
        response.setId(shopVoucher.getId());
        response.setShopId(shopVoucher.getShop().getId());
        response.setTitle(shopVoucher.getTitle());
        response.setDescription(shopVoucher.getDescription());
        response.setVoucherCode(shopVoucher.getVoucherCode());
        response.setDiscountType(shopVoucher.getDiscountType());
        response.setDiscountValue(shopVoucher.getDiscountValue());
        response.setMinimumSpend(shopVoucher.getMinimumSpend());
        response.setMaximumDiscount(shopVoucher.getMaximumDiscount());
        response.setValidFrom(shopVoucher.getValidFrom());
        response.setValidUntil(shopVoucher.getValidUntil());
        response.setRemainingSeconds(calculateRemainingSeconds(
                shopVoucher.getValidFrom(),
                shopVoucher.getValidUntil()
        ));
        response.setUsageLimit(shopVoucher.getUsageLimit());
        response.setRemainingUsage(calculateRemainingUsage(shopVoucher));
        response.setAvailable(isAvailable(shopVoucher));
        return response;
    }

    private Integer calculateRemainingUsage(ShopVoucher shopVoucher) {
        if (shopVoucher.getUsageLimit() == null) {
            return null;
        }
        long appliedRedemptions = shopVoucher.getRedemptions() == null
                ? 0L
                : shopVoucher.getRedemptions().stream()
                        .filter(redemption -> redemption.getRedemptionStatus() == RedemptionStatus.APPLIED)
                        .count();
        return Math.max(shopVoucher.getUsageLimit() - Math.toIntExact(appliedRedemptions), 0);
    }

    private Long calculateRemainingSeconds(LocalDateTime validFrom, LocalDateTime validUntil) {
        if (validUntil == null || !isActive(validFrom, validUntil)) {
            return null;
        }
        return Math.max(Duration.between(LocalDateTime.now(), validUntil).getSeconds(), 0L);
    }

    private boolean isAvailable(ShopVoucher shopVoucher) {
        Integer remainingUsage = calculateRemainingUsage(shopVoucher);
        return isActive(shopVoucher.getValidFrom(), shopVoucher.getValidUntil())
                && (remainingUsage == null || remainingUsage > 0);
    }

    private boolean isActive(LocalDateTime validFrom, LocalDateTime validUntil) {
        LocalDateTime now = LocalDateTime.now();
        return (validFrom == null || !validFrom.isAfter(now))
                && (validUntil == null || !validUntil.isBefore(now));
    }
}
