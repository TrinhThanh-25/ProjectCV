package com.trinhthanh.marketplace.order.internal.web.buyer.response;

import com.trinhthanh.marketplace.cart.api.CheckoutItem;
import com.trinhthanh.marketplace.cart.api.UnavailableReason;
import com.trinhthanh.marketplace.order.internal.service.BuyNowQuote;
import com.trinhthanh.marketplace.promotion.api.Quote;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * What a buy now would cost. It carries only public Product facts and the caller's own wallet: no SKU, no On-hand
 * quantity and no Shop owner's ID. Every amount is 0 when the item cannot be bought.
 */
public record BuyNowQuoteResponse(
        Item item,
        Shop shop,
        @Nullable AppliedVoucher shopVoucher,
        @Nullable AppliedVoucher platformVoucher,
        List<VoucherOffer> shopVouchers,
        List<VoucherOffer> wallet,
        Money merchandiseTotal,
        Money shopDiscount,
        Money platformDiscount,
        Money shippingFee,
        Money payableTotal) {

    public BuyNowQuoteResponse {
        shopVouchers = List.copyOf(shopVouchers);
        wallet = List.copyOf(wallet);
    }

    public static BuyNowQuoteResponse from(BuyNowQuote quote, ImageUrls imageUrls) {
        var basket = quote.basket();
        CheckoutItem item = basket.cart().items().get(0);
        ShopSummary shop = Objects.requireNonNull(basket.shop());
        return new BuyNowQuoteResponse(
                new Item(
                        item.variantId(),
                        item.productId(),
                        item.productName(),
                        Objects.requireNonNull(basket.productSlug()),
                        item.optionValues(),
                        imageUrls.ofNullable(item.imageId()),
                        item.unitPrice(),
                        item.quantity(),
                        basket.availableQuantity(),
                        item.unitPrice().multiply(item.quantity()),
                        quote.purchasable(),
                        item.unavailableReason()),
                new Shop(shop.id().value(), shop.name(), shop.slug()),
                AppliedVoucher.from(basket.cart().shopVouchers().get(shop.id())),
                AppliedVoucher.from(basket.cart().platform()),
                basket.shopOffers().stream().map(VoucherOffer::from).toList(),
                basket.wallet().stream().map(VoucherOffer::from).toList(),
                quote.merchandiseTotal(),
                quote.shopDiscount(),
                quote.platformDiscount(),
                quote.shippingFee(),
                quote.payableTotal());
    }

    /** The one line. {@code unavailableReason} is null while it can be bought. */
    public record Item(
            UUID variantId,
            UUID productId,
            String productName,
            String productSlug,
            List<String> optionValues,
            @Nullable ImageResponse image,
            Money unitPrice,
            int quantity,
            int availableQuantity,
            Money lineTotal,
            boolean purchasable,
            @Nullable UnavailableReason unavailableReason) {

        public Item {
            optionValues = List.copyOf(optionValues);
        }
    }

    /** The Variant's Shop. */
    public record Shop(UUID id, String name, String slug) {}

    /** A chosen voucher: {@code applicable} is false with a {@code reason} when it does not qualify. */
    public record AppliedVoucher(
            UUID voucherId,
            String code,
            String title,
            boolean applicable,
            @Nullable String reason,
            Money savings) {

        static @Nullable AppliedVoucher from(Quote.@Nullable Applied applied) {
            return applied == null
                    ? null
                    : new AppliedVoucher(
                            applied.voucherId(),
                            applied.code(),
                            applied.title(),
                            applied.applicable(),
                            applied.reason(),
                            applied.savings());
        }
    }

    /** A voucher the Buyer could use: what it would save, or the {@code reason} it would not. */
    public record VoucherOffer(
            UUID voucherId,
            String code,
            String title,
            @Nullable String reason,
            Money savings) {

        static VoucherOffer from(Quote.Offer offer) {
            return new VoucherOffer(offer.voucherId(), offer.code(), offer.title(), offer.reason(), offer.savings());
        }
    }
}
