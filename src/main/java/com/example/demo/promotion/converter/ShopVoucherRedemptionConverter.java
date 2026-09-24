package com.example.demo.promotion.converter;

import com.example.demo.promotion.dto.request.ShopVoucherRedemptionRequest;
import com.example.demo.promotion.dto.response.ShopVoucherRedemptionResponse;
import com.example.demo.promotion.entity.ShopVoucherRedemption;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ShopVoucherRedemptionConverter {

    public ShopVoucherRedemption toEntity(ShopVoucherRedemptionRequest shopVoucherRedemptionRequest) {
        ShopVoucherRedemption shopVoucherRedemption = new ShopVoucherRedemption();
        shopVoucherRedemption.setAppliedDiscount(shopVoucherRedemptionRequest.getAppliedDiscount());
        shopVoucherRedemption.setRedeemedAt(shopVoucherRedemptionRequest.getRedeemedAt());
        shopVoucherRedemption.setRedemptionStatus(shopVoucherRedemptionRequest.getRedemptionStatus());
        return shopVoucherRedemption;
    }

    public ShopVoucherRedemptionResponse toResponse(ShopVoucherRedemption shopVoucherRedemption) {
        ShopVoucherRedemptionResponse shopVoucherRedemptionResponse = new ShopVoucherRedemptionResponse();
        shopVoucherRedemptionResponse.setId(shopVoucherRedemption.getId());
        shopVoucherRedemptionResponse.setAppliedDiscount(shopVoucherRedemption.getAppliedDiscount());
        shopVoucherRedemptionResponse.setRedeemedAt(shopVoucherRedemption.getRedeemedAt());
        shopVoucherRedemptionResponse.setRedemptionStatus(shopVoucherRedemption.getRedemptionStatus());
        shopVoucherRedemptionResponse.setShopVoucherId(
            shopVoucherRedemption.getShopVoucher() == null ? null : shopVoucherRedemption.getShopVoucher().getId()
        );
        shopVoucherRedemptionResponse.setOrderId(
            shopVoucherRedemption.getOrder() == null ? null : shopVoucherRedemption.getOrder().getId()
        );
        return shopVoucherRedemptionResponse;
    }

    public List<ShopVoucherRedemptionResponse> toResponseList(List<ShopVoucherRedemption> entities) {
        return entities.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            ShopVoucherRedemptionRequest shopVoucherRedemptionRequest,
            ShopVoucherRedemption shopVoucherRedemption
    ) {
        shopVoucherRedemption.setAppliedDiscount(shopVoucherRedemptionRequest.getAppliedDiscount());
        shopVoucherRedemption.setRedeemedAt(shopVoucherRedemptionRequest.getRedeemedAt());
        shopVoucherRedemption.setRedemptionStatus(shopVoucherRedemptionRequest.getRedemptionStatus());
    }
}
