package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.cart.api.BuyNowBasket;
import com.trinhthanh.marketplace.cart.api.CartApi;
import com.trinhthanh.marketplace.cart.api.CheckoutItem;
import com.trinhthanh.marketplace.cart.api.UnavailableReason;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.order.exception.OrderErrorCode;
import com.trinhthanh.marketplace.promotion.api.Quote.Applied;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.money.Money;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Prices a buy now without placing it, through the same {@link CartApi#buyNow} that checkout reads, so the two never
 * disagree. Refuses only when there is nothing to quote; a short Stock or a voucher that does not qualify is a flag.
 */
@Service
public class BuyNowQuoteService {

    private final CartApi cart;
    private final Money shippingFee;

    BuyNowQuoteService(CartApi cart, ShippingFee shippingFee) {
        this.cart = cart;
        this.shippingFee = shippingFee.perOrder();
    }

    @Transactional(readOnly = true)
    public BuyNowQuote quote(
            UserId buyer,
            UUID variantId,
            int quantity,
            @Nullable UUID shopVoucherId,
            @Nullable UUID platformVoucherId) {
        BuyNowBasket basket = cart.buyNow(buyer, variantId, quantity, shopVoucherId, platformVoucherId);
        if (basket.ownShop()) {
            throw new DomainException(OrderErrorCode.ORDER_OWN_PRODUCT);
        }
        CheckoutItem item =
                basket.cart().items().isEmpty() ? null : basket.cart().items().get(0);
        UnavailableReason reason = item == null ? UnavailableReason.PRODUCT_UNAVAILABLE : item.unavailableReason();
        if (item == null
                || reason == UnavailableReason.PRODUCT_UNAVAILABLE
                || reason == UnavailableReason.SHOP_UNAVAILABLE) {
            throw new DomainException(
                    OrderErrorCode.ORDER_ITEMS_UNAVAILABLE,
                    OrderErrorCode.ORDER_ITEMS_UNAVAILABLE.description(),
                    Map.of(),
                    Map.of(
                            "items",
                            List.of(new UnavailableItem(
                                    null,
                                    variantId,
                                    reason == null ? UnavailableReason.PRODUCT_UNAVAILABLE : reason))));
        }
        boolean purchasable = reason == null;
        Money zero = Money.zero(shippingFee.currency());
        Money merchandise = purchasable ? item.unitPrice().multiply(quantity) : zero;
        Applied shopVoucher = basket.cart()
                .shopVouchers()
                .get(Objects.requireNonNull(basket.shop()).id());
        Money shopDiscount = purchasable && shopVoucher != null ? shopVoucher.savings() : zero;
        Money platformDiscount = purchasable ? basket.cart().platformDiscount() : zero;
        Money fee = purchasable ? shippingFee : zero;
        return new BuyNowQuote(
                basket,
                purchasable,
                merchandise,
                shopDiscount,
                platformDiscount,
                fee,
                purchasable
                        ? merchandise
                                .subtract(shopDiscount)
                                .subtract(platformDiscount)
                                .add(fee)
                        : zero);
    }
}
