package com.example.demo.promotion.converter;

import com.example.demo.promotion.dto.request.PlatformVoucherRedemptionRequest;
import com.example.demo.promotion.dto.response.PlatformVoucherRedemptionResponse;
import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PlatformVoucherRedemptionConverter {

    public PlatformVoucherRedemption toEntity(
            PlatformVoucherRedemptionRequest platformVoucherRedemptionRequest) {
        PlatformVoucherRedemption platformVoucherRedemption = new PlatformVoucherRedemption();
        platformVoucherRedemption.setAppliedDiscount(platformVoucherRedemptionRequest.getAppliedDiscount());
        platformVoucherRedemption.setRedeemedAt(platformVoucherRedemptionRequest.getRedeemedAt());
        platformVoucherRedemption.setRedemptionStatus(platformVoucherRedemptionRequest.getRedemptionStatus());
        return platformVoucherRedemption;
    }

    public PlatformVoucherRedemptionResponse toResponse(PlatformVoucherRedemption platformVoucherRedemption) {
        PlatformVoucherRedemptionResponse platformVoucherRedemptionResponse =
                new PlatformVoucherRedemptionResponse();
        platformVoucherRedemptionResponse.setId(platformVoucherRedemption.getId());
        platformVoucherRedemptionResponse.setAppliedDiscount(platformVoucherRedemption.getAppliedDiscount());
        platformVoucherRedemptionResponse.setRedeemedAt(platformVoucherRedemption.getRedeemedAt());
        platformVoucherRedemptionResponse.setRedemptionStatus(
            platformVoucherRedemption.getRedemptionStatus()
        );
        platformVoucherRedemptionResponse.setPlatformVoucherId(
            platformVoucherRedemption.getPlatformVoucher() == null ? null : platformVoucherRedemption.getPlatformVoucher().getId()
        );
        platformVoucherRedemptionResponse.setCheckoutId(
            platformVoucherRedemption.getCheckout() == null ? null : platformVoucherRedemption.getCheckout().getId()
        );
        return platformVoucherRedemptionResponse;
    }

    public List<PlatformVoucherRedemptionResponse> toResponseList(
            List<PlatformVoucherRedemption> platformVoucherRedemptions) {
        return platformVoucherRedemptions.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            PlatformVoucherRedemptionRequest platformVoucherRedemptionRequest,
            PlatformVoucherRedemption platformVoucherRedemption
    ) {
        platformVoucherRedemption.setAppliedDiscount(platformVoucherRedemptionRequest.getAppliedDiscount());
        platformVoucherRedemption.setRedeemedAt(platformVoucherRedemptionRequest.getRedeemedAt());
        platformVoucherRedemption.setRedemptionStatus(platformVoucherRedemptionRequest.getRedemptionStatus());
    }
}
