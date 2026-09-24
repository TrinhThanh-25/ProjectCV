package com.example.demo.promotion.converter;

import com.example.demo.promotion.dto.request.ShopVoucherRequest;
import com.example.demo.promotion.dto.response.ShopVoucherResponse;
import com.example.demo.promotion.entity.ShopVoucher;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ShopVoucherConverter {

    public ShopVoucher toEntity(ShopVoucherRequest shopVoucherRequest) {
        ShopVoucher shopVoucher = new ShopVoucher();
        shopVoucher.setVoucherCode(shopVoucherRequest.getVoucherCode());
        shopVoucher.setDiscountType(shopVoucherRequest.getDiscountType());
        shopVoucher.setDiscountValue(shopVoucherRequest.getDiscountValue());
        shopVoucher.setMinimumSpend(shopVoucherRequest.getMinimumSpend());
        shopVoucher.setMaximumDiscount(shopVoucherRequest.getMaximumDiscount());
        shopVoucher.setValidFrom(shopVoucherRequest.getValidFrom());
        shopVoucher.setValidUntil(shopVoucherRequest.getValidUntil());
        shopVoucher.setUsageLimit(shopVoucherRequest.getUsageLimit());
        return shopVoucher;
    }

    public ShopVoucherResponse toResponse(ShopVoucher shopVoucher) {
        ShopVoucherResponse shopVoucherResponse = new ShopVoucherResponse();
        shopVoucherResponse.setId(shopVoucher.getId());
        shopVoucherResponse.setVoucherCode(shopVoucher.getVoucherCode());
        shopVoucherResponse.setDiscountType(shopVoucher.getDiscountType());
        shopVoucherResponse.setDiscountValue(shopVoucher.getDiscountValue());
        shopVoucherResponse.setMinimumSpend(shopVoucher.getMinimumSpend());
        shopVoucherResponse.setMaximumDiscount(shopVoucher.getMaximumDiscount());
        shopVoucherResponse.setValidFrom(shopVoucher.getValidFrom());
        shopVoucherResponse.setValidUntil(shopVoucher.getValidUntil());
        shopVoucherResponse.setUsageLimit(shopVoucher.getUsageLimit());
        shopVoucherResponse.setShopId(shopVoucher.getShop() == null ? null : shopVoucher.getShop().getId());
        return shopVoucherResponse;
    }

    public List<ShopVoucherResponse> toResponseList(List<ShopVoucher> shopVouchers) {
        return shopVouchers.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            ShopVoucherRequest shopVoucherRequest,
            ShopVoucher shopVoucher
    ) {
        shopVoucher.setVoucherCode(shopVoucherRequest.getVoucherCode());
        shopVoucher.setDiscountType(shopVoucherRequest.getDiscountType());
        shopVoucher.setDiscountValue(shopVoucherRequest.getDiscountValue());
        shopVoucher.setMinimumSpend(shopVoucherRequest.getMinimumSpend());
        shopVoucher.setMaximumDiscount(shopVoucherRequest.getMaximumDiscount());
        shopVoucher.setValidFrom(shopVoucherRequest.getValidFrom());
        shopVoucher.setValidUntil(shopVoucherRequest.getValidUntil());
        shopVoucher.setUsageLimit(shopVoucherRequest.getUsageLimit());
    }
}
