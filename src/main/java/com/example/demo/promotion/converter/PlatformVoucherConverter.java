package com.example.demo.promotion.converter;

import com.example.demo.promotion.dto.request.PlatformVoucherRequest;
import com.example.demo.promotion.dto.response.PlatformVoucherResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PlatformVoucherConverter {

    public PlatformVoucher toEntity(PlatformVoucherRequest platformVoucherRequest) {
        PlatformVoucher platformVoucher = new PlatformVoucher();
        platformVoucher.setVoucherCode(platformVoucherRequest.getVoucherCode());
        platformVoucher.setDiscountType(platformVoucherRequest.getDiscountType());
        platformVoucher.setDiscountValue(platformVoucherRequest.getDiscountValue());
        platformVoucher.setMinimumSpend(platformVoucherRequest.getMinimumSpend());
        platformVoucher.setMaximumDiscount(platformVoucherRequest.getMaximumDiscount());
        platformVoucher.setValidFrom(platformVoucherRequest.getValidFrom());
        platformVoucher.setValidUntil(platformVoucherRequest.getValidUntil());
        platformVoucher.setUsageLimit(platformVoucherRequest.getUsageLimit());
        return platformVoucher;
    }

    public PlatformVoucherResponse toResponse(PlatformVoucher platformVoucher) {
        PlatformVoucherResponse platformVoucherResponse = new PlatformVoucherResponse();
        platformVoucherResponse.setId(platformVoucher.getId());
        platformVoucherResponse.setVoucherCode(platformVoucher.getVoucherCode());
        platformVoucherResponse.setDiscountType(platformVoucher.getDiscountType());
        platformVoucherResponse.setDiscountValue(platformVoucher.getDiscountValue());
        platformVoucherResponse.setMinimumSpend(platformVoucher.getMinimumSpend());
        platformVoucherResponse.setMaximumDiscount(platformVoucher.getMaximumDiscount());
        platformVoucherResponse.setValidFrom(platformVoucher.getValidFrom());
        platformVoucherResponse.setValidUntil(platformVoucher.getValidUntil());
        platformVoucherResponse.setUsageLimit(platformVoucher.getUsageLimit());
        return platformVoucherResponse;
    }

    public List<PlatformVoucherResponse> toResponseList(List<PlatformVoucher> platformVouchers) {
        return platformVouchers.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            PlatformVoucherRequest platformVoucherRequest,
            PlatformVoucher platformVoucher
    ) {
        platformVoucher.setVoucherCode(platformVoucherRequest.getVoucherCode());
        platformVoucher.setDiscountType(platformVoucherRequest.getDiscountType());
        platformVoucher.setDiscountValue(platformVoucherRequest.getDiscountValue());
        platformVoucher.setMinimumSpend(platformVoucherRequest.getMinimumSpend());
        platformVoucher.setMaximumDiscount(platformVoucherRequest.getMaximumDiscount());
        platformVoucher.setValidFrom(platformVoucherRequest.getValidFrom());
        platformVoucher.setValidUntil(platformVoucherRequest.getValidUntil());
        platformVoucher.setUsageLimit(platformVoucherRequest.getUsageLimit());
    }
}
