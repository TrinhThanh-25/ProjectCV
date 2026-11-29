package com.example.demo.cart.converter;

import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.cart.dto.response.CartShopResponse;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.entity.CartShopVoucher;
import com.example.demo.promotion.converter.PlatformVoucherConverter;
import com.example.demo.promotion.converter.UserPlatformVoucherConverter;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.util.VoucherDiscountCalculator;
import com.example.demo.promotion.util.VoucherUtils;
import com.example.demo.shop.entity.Shop;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CartConverter {

    private final CartShopConverter cartShopConverter;
    private final UserPlatformVoucherConverter userPlatformVoucherConverter;
    private final PlatformVoucherConverter platformVoucherConverter;

    public CartResponse toResponse(
        Cart cart,
        UserPlatformVoucher allocation,
        Map<Long, Long> shopUsageCounts,
        long platformUsageCount
    ) {
        List<CartShopResponse> shops = convertToCartShopResponseList(cart, shopUsageCounts);
        BigDecimal merchandiseTotal = shops
            .stream()
            .map(CartShopResponse::getSubtotal)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal shopDiscountTotal = shops
            .stream()
            .map(CartShopResponse::getDiscountTotal)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal platformBase = merchandiseTotal.subtract(shopDiscountTotal).max(BigDecimal.ZERO);
        BigDecimal platformDiscount = BigDecimal.ZERO;
        PlatformVoucher voucher = cart.getPlatformVoucher();
        PlatformVoucherSummaryResponse platformVoucherResponse = null;
        if (voucher != null) {
            platformVoucherResponse =
                allocation == null
                    ? platformVoucherConverter
                          .toSummaryResponse(voucher, platformUsageCount)
                          .toBuilder()
                          .quantity(0)
                          .available(false)
                          .build()
                    : userPlatformVoucherConverter.toSummaryResponse(
                          allocation,
                          platformUsageCount
                      );
            boolean eligible = VoucherUtils.isEligible(
                platformBase,
                voucher.getMinimumSpend(),
                platformVoucherResponse.getAvailable()
            );
            platformVoucherResponse.setAvailable(eligible);
            if (eligible) {
                platformDiscount = VoucherDiscountCalculator.calculate(
                    platformBase,
                    voucher.getDiscountType(),
                    voucher.getDiscountValue(),
                    voucher.getMinimumSpend(),
                    voucher.getMaximumDiscount()
                );
            }
        }
        return CartResponse.builder()
            .id(cart.getId())
            .shops(shops)
            .platformVoucher(platformVoucherResponse)
            .merchandiseTotal(merchandiseTotal)
            .shopDiscountTotal(shopDiscountTotal)
            .platformDiscountTotal(platformDiscount)
            .discountTotal(shopDiscountTotal.add(platformDiscount))
            .totalPrice(platformBase.subtract(platformDiscount).max(BigDecimal.ZERO))
            .selectedCount(
                (int) shops
                    .stream()
                    .flatMap(shop -> shop.getItems().stream())
                    .filter(item -> Boolean.TRUE.equals(item.getIsSelected()))
                    .count()
            )
            .totalQuantity(
                shops
                    .stream()
                    .flatMap(shop -> shop.getItems().stream())
                    .mapToLong(item ->
                        item.getQuantity() == null ? 0L : Math.max(item.getQuantity().longValue(), 0L)
                    )
                    .sum()
            )
            .build();
    }

    private List<CartShopResponse> convertToCartShopResponseList(
        Cart cart,
        Map<Long, Long> shopUsageCounts
    ) {
        Map<Long, Shop> shops = new LinkedHashMap<>();
        Map<Long, List<CartItem>> groupedItems = new LinkedHashMap<>();
        for (CartItem item : cart.getCartItems() == null
            ? List.<CartItem>of()
            : cart.getCartItems()) {
            Shop shop = item.getProductVariant().getProduct().getShop();
            shops.putIfAbsent(shop.getId(), shop);
            groupedItems.computeIfAbsent(shop.getId(), ignored -> new ArrayList<>()).add(item);
        }
        List<CartShopResponse> responses = new ArrayList<>();
        for (Shop shop : shops.values()) {
            ShopVoucher voucher = (
                cart.getShopVouchers() == null ? List.<CartShopVoucher>of() : cart.getShopVouchers()
            )
                .stream()
                .map(CartShopVoucher::getShopVoucher)
                .filter(candidate -> Objects.equals(candidate.getShop().getId(), shop.getId()))
                .findFirst()
                .orElse(null);
            responses.add(
                cartShopConverter.toResponse(
                    shop,
                    groupedItems.get(shop.getId()),
                    voucher,
                    voucher == null ? 0L : shopUsageCounts.getOrDefault(voucher.getId(), 0L)
                )
            );
        }
        return responses;
    }
}
