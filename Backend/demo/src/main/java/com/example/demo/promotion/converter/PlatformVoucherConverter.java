package com.example.demo.promotion.converter;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Component;

import com.example.demo.promotion.dto.request.PlatformVoucherRequest;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.UserPlatformVoucher;

@Component
public class PlatformVoucherConverter {

    public PlatformVoucher toEntity(PlatformVoucherRequest platformVoucherRequest) {
        PlatformVoucher platformVoucher = new PlatformVoucher();
        updateEntity(platformVoucherRequest, platformVoucher);
        return platformVoucher;
    }

    public PlatformVoucherSummaryResponse toSummaryResponse(PlatformVoucher platformVoucher) {
        PlatformVoucherSummaryResponse response = new PlatformVoucherSummaryResponse();
        response.setId(platformVoucher.getId());
        response.setTitle(platformVoucher.getTitle());
        response.setValidFrom(platformVoucher.getValidFrom());
        response.setValidUntil(platformVoucher.getValidUntil());
        response.setRemainingSeconds(calculateRemainingSeconds(
                platformVoucher.getValidFrom(),
                platformVoucher.getValidUntil()
        ));
        response.setQuantity(null);
        response.setAvailable(isActive(platformVoucher.getValidFrom(), platformVoucher.getValidUntil()));
        return response;
    }

    public PlatformVoucherSummaryResponse toSummaryResponse(UserPlatformVoucher userPlatformVoucher) {
        PlatformVoucherSummaryResponse response = toSummaryResponse(userPlatformVoucher.getPlatformVoucher());
        response.setQuantity(userPlatformVoucher.getQuantity());
        response.setAvailable(Boolean.TRUE.equals(response.getAvailable())
                && userPlatformVoucher.getQuantity() != null
                && userPlatformVoucher.getQuantity() > 0);
        return response;
    }

    public List<PlatformVoucherSummaryResponse> toSummaryResponseList(
            List<PlatformVoucher> platformVouchers) {
        return platformVouchers.stream().map(this::toSummaryResponse).toList();
    }

    public PlatformVoucherDetailResponse toDetailResponse(PlatformVoucher platformVoucher) {
        PlatformVoucherDetailResponse response = new PlatformVoucherDetailResponse();
        response.setId(platformVoucher.getId());
        response.setTitle(platformVoucher.getTitle());
        response.setDescription(platformVoucher.getDescription());
        response.setVoucherCode(platformVoucher.getVoucherCode());
        response.setDiscountType(platformVoucher.getDiscountType());
        response.setDiscountValue(platformVoucher.getDiscountValue());
        response.setMinimumSpend(platformVoucher.getMinimumSpend());
        response.setMaximumDiscount(platformVoucher.getMaximumDiscount());
        response.setValidFrom(platformVoucher.getValidFrom());
        response.setValidUntil(platformVoucher.getValidUntil());
        response.setRemainingSeconds(calculateRemainingSeconds(
                platformVoucher.getValidFrom(),
                platformVoucher.getValidUntil()
        ));
        response.setUsageLimit(platformVoucher.getUsageLimit());
        response.setQuantity(null);
        response.setAvailable(isActive(platformVoucher.getValidFrom(), platformVoucher.getValidUntil()));
        return response;
    }

    public PlatformVoucherDetailResponse toDetailResponse(UserPlatformVoucher userPlatformVoucher) {
        PlatformVoucherDetailResponse response = toDetailResponse(userPlatformVoucher.getPlatformVoucher());
        response.setQuantity(userPlatformVoucher.getQuantity());
        response.setAvailable(Boolean.TRUE.equals(response.getAvailable())
                && userPlatformVoucher.getQuantity() != null
                && userPlatformVoucher.getQuantity() > 0);
        return response;
    }

    public List<PlatformVoucherSummaryResponse> toSummaryResponseListFromAllocations(
            List<UserPlatformVoucher> userPlatformVouchers) {
        return userPlatformVouchers.stream().map(this::toSummaryResponse).toList();
    }

    public void updateEntity(
            PlatformVoucherRequest platformVoucherRequest,
            PlatformVoucher platformVoucher) {
        platformVoucher.setTitle(platformVoucherRequest.getTitle());
        platformVoucher.setDescription(platformVoucherRequest.getDescription());
        platformVoucher.setVoucherCode(platformVoucherRequest.getVoucherCode());
        platformVoucher.setDiscountType(platformVoucherRequest.getDiscountType());
        platformVoucher.setDiscountValue(platformVoucherRequest.getDiscountValue());
        platformVoucher.setMinimumSpend(platformVoucherRequest.getMinimumSpend());
        platformVoucher.setMaximumDiscount(platformVoucherRequest.getMaximumDiscount());
        platformVoucher.setValidFrom(platformVoucherRequest.getValidFrom());
        platformVoucher.setValidUntil(platformVoucherRequest.getValidUntil());
        platformVoucher.setUsageLimit(platformVoucherRequest.getUsageLimit());
    }

    private Long calculateRemainingSeconds(LocalDateTime validFrom, LocalDateTime validUntil) {
        if (validUntil == null || !isActive(validFrom, validUntil)) {
            return null;
        }
        return Math.max(Duration.between(LocalDateTime.now(), validUntil).getSeconds(), 0L);
    }

    private boolean isActive(LocalDateTime validFrom, LocalDateTime validUntil) {
        LocalDateTime now = LocalDateTime.now();
        return (validFrom == null || !validFrom.isAfter(now))
                && (validUntil == null || !validUntil.isBefore(now));
    }
}
