package com.trinhthanh.marketplace.cart.internal.web.buyer.response;

import com.trinhthanh.marketplace.cart.api.UnavailableReason;
import com.trinhthanh.marketplace.cart.internal.service.CartView;
import com.trinhthanh.marketplace.promotion.api.Quote;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The caller's Cart. It carries no SKU, no On-hand or reserved quantity, no Seller's ID and no Product or Shop status:
 * {@code purchasable} and {@code unavailableReason} say what is wrong with an item.
 */
public record CartResponse(
        List<ShopGroup> shops,
        int selectedCount,
        int selectedQuantity,
        Money merchandiseTotal,
        @Nullable AppliedVoucher platformVoucher,
        List<VoucherOffer> wallet,
        Money shopDiscountTotal,
        Money platformDiscount,
        Money subtotal) {

    public CartResponse {
        shops = List.copyOf(shops);
        wallet = List.copyOf(wallet);
    }

    public static CartResponse from(CartView view, ImageUrls imageUrls) {
        return new CartResponse(
                view.shops().stream()
                        .map(shop -> ShopGroup.from(shop, imageUrls))
                        .toList(),
                view.selectedCount(),
                view.selectedQuantity(),
                view.merchandiseTotal(),
                AppliedVoucher.from(view.platformVoucher()),
                view.wallet().stream().map(VoucherOffer::from).toList(),
                view.shopDiscountTotal(),
                view.platformDiscount(),
                view.subtotal());
    }

    /**
     * A voucher applied to the Cart. It stays when it stops qualifying: {@code applicable} is then false, with the
     * {@code reason} (a {@code PROMOTION_*} code or {@code NO_SELECTED_ITEMS}) and savings 0.
     */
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

    /** A voucher the Buyer could apply: what it would save, or the {@code reason} it would not. */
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

    /** One Shop's items, the subtotal of its selected, purchasable ones, and its vouchers. */
    public record ShopGroup(
            UUID shopId,
            String name,
            String slug,
            List<Item> items,
            Money subtotal,
            @Nullable AppliedVoucher voucher,
            List<VoucherOffer> vouchers) {

        public ShopGroup {
            items = List.copyOf(items);
            vouchers = List.copyOf(vouchers);
        }

        static ShopGroup from(CartView.ShopGroup group, ImageUrls imageUrls) {
            return new ShopGroup(
                    group.shopId(),
                    group.name(),
                    group.slug(),
                    group.items().stream()
                            .map(item -> Item.from(item, imageUrls))
                            .toList(),
                    group.subtotal(),
                    AppliedVoucher.from(group.voucher()),
                    group.vouchers().stream().map(VoucherOffer::from).toList());
        }
    }

    /** One Cart item. {@code unavailableReason} is null while it can be bought. */
    public record Item(
            UUID itemId,
            UUID variantId,
            UUID productId,
            String productName,
            String productSlug,
            List<String> optionValues,
            @Nullable ImageResponse image,
            Money unitPrice,
            Money lineTotal,
            int quantity,
            int availableQuantity,
            boolean selected,
            boolean purchasable,
            @Nullable UnavailableReason unavailableReason,
            Instant addedAt) {

        public Item {
            optionValues = List.copyOf(optionValues);
        }

        static Item from(CartView.Item item, ImageUrls imageUrls) {
            return new Item(
                    item.itemId(),
                    item.variantId(),
                    item.productId(),
                    item.productName(),
                    item.productSlug(),
                    item.optionValues(),
                    imageUrls.ofNullable(item.imageId()),
                    item.unitPrice(),
                    item.lineTotal(),
                    item.quantity(),
                    item.availableQuantity(),
                    item.selected(),
                    item.purchasable(),
                    item.unavailableReason(),
                    item.addedAt());
        }
    }
}
