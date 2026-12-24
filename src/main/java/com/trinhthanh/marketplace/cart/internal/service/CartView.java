package com.trinhthanh.marketplace.cart.internal.service;

import com.trinhthanh.marketplace.cart.api.UnavailableReason;
import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The Cart as built for a response: Shop groups, newest first, with totals over the selected, purchasable items. */
public record CartView(List<ShopGroup> shops, int selectedCount, int selectedQuantity, Money merchandiseTotal) {

    public CartView {
        shops = List.copyOf(shops);
    }

    /** One Shop's items. {@code subtotal} covers its selected, purchasable items. */
    public record ShopGroup(UUID shopId, String name, String slug, List<Item> items, Money subtotal) {

        public ShopGroup {
            items = List.copyOf(items);
        }
    }

    /** One Cart item with the current facts about its Variant. */
    public record Item(
            UUID itemId,
            UUID variantId,
            UUID productId,
            String productName,
            String productSlug,
            List<String> optionValues,
            @Nullable UUID imageId,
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
    }
}
