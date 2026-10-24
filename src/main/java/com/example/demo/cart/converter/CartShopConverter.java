package com.example.demo.cart.converter;

import com.example.demo.cart.dto.response.CartItemResponse;
import com.example.demo.cart.dto.response.CartShopResponse;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.promotion.converter.ShopVoucherConverter;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.util.VoucherDiscountCalculator;
import com.example.demo.promotion.util.VoucherUtils;
import com.example.demo.shop.entity.Shop;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CartShopConverter {

    private final CartItemConverter cartItemConverter;
    private final ShopVoucherConverter shopVoucherConverter;

    public CartShopResponse toResponse(
        Shop shop,
        List<CartItem> items,
        ShopVoucher voucher,
        long usedCount
    ) {
        List<CartItemResponse> itemResponses = cartItemConverter.toResponseList(items);
        BigDecimal subtotal = itemResponses
            .stream()
            .filter(
                item ->
                    Boolean.TRUE.equals(item.getIsSelected()) &&
                    Boolean.TRUE.equals(item.getIsPurchasable())
            )
            .map(CartItemResponse::getTotalPrice)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal discount = BigDecimal.ZERO;
        ShopVoucherSummaryResponse shopVoucherResponse = null;
        if (voucher != null) {
            shopVoucherResponse = shopVoucherConverter.toSummaryResponse(voucher, usedCount);
            boolean eligible = VoucherUtils.isEligible(
                subtotal,
                voucher.getMinimumSpend(),
                shopVoucherResponse.getAvailable()
            );
            shopVoucherResponse.setAvailable(eligible);
            if (eligible) {
                discount = VoucherDiscountCalculator.calculate(
                    subtotal,
                    voucher.getDiscountType(),
                    voucher.getDiscountValue(),
                    voucher.getMinimumSpend(),
                    voucher.getMaximumDiscount()
                );
            }
        }
        return CartShopResponse.builder()
            .shopId(shop.getId())
            .shopName(shop.getShopName())
            .shopStatus(shop.getShopStatus())
            .items(itemResponses)
            .shopVoucher(shopVoucherResponse)
            .subtotal(subtotal)
            .discountTotal(discount)
            .totalPrice(subtotal.subtract(discount))
            .build();
    }
}
