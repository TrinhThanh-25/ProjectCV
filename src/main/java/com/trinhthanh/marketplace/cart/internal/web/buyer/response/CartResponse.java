package com.trinhthanh.marketplace.cart.internal.web.buyer.response;

import com.trinhthanh.marketplace.cart.internal.service.CartView;
import com.trinhthanh.marketplace.cart.internal.service.UnavailableReason;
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
public record CartResponse(List<ShopGroup> shops, int selectedCount, int selectedQuantity, Money merchandiseTotal) {

    public CartResponse {
        shops = List.copyOf(shops);
    }

    public static CartResponse from(CartView view, ImageUrls imageUrls) {
        return new CartResponse(
                view.shops().stream()
                        .map(shop -> ShopGroup.from(shop, imageUrls))
                        .toList(),
                view.selectedCount(),
                view.selectedQuantity(),
                view.merchandiseTotal());
    }

    /** One Shop's items and the subtotal of its selected, purchasable ones. */
    public record ShopGroup(UUID shopId, String name, String slug, List<Item> items, Money subtotal) {

        public ShopGroup {
            items = List.copyOf(items);
        }

        static ShopGroup from(CartView.ShopGroup group, ImageUrls imageUrls) {
            return new ShopGroup(
                    group.shopId(),
                    group.name(),
                    group.slug(),
                    group.items().stream()
                            .map(item -> Item.from(item, imageUrls))
                            .toList(),
                    group.subtotal());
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
