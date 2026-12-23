package com.trinhthanh.marketplace.engagement.internal.service;

import com.trinhthanh.marketplace.catalog.api.CatalogApi;
import com.trinhthanh.marketplace.catalog.api.WishlistProduct;
import com.trinhthanh.marketplace.engagement.internal.entity.WishlistItem;
import com.trinhthanh.marketplace.engagement.internal.repository.WishlistItemRepository;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import com.trinhthanh.marketplace.shared.paging.KeysetPage;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads a User's Wishlist. A page reads Products, Shops and Stock through their modules' APIs at request time, never
 * from a projection, so it is never stale: one query for the items and one batch call each, whatever the page holds.
 */
@Service
public class WishlistQueryService {

    private final WishlistItemRepository items;
    private final CatalogApi catalog;
    private final InventoryApi inventory;
    private final ShopApi shops;

    WishlistQueryService(WishlistItemRepository items, CatalogApi catalog, InventoryApi inventory, ShopApi shops) {
        this.items = items;
        this.catalog = catalog;
        this.inventory = inventory;
        this.shops = shops;
    }

    /** Whether the User saved this Product, whatever its status. */
    @Transactional(readOnly = true)
    public boolean isSaved(UserId user, UUID productId) {
        return items.existsByUserIdAndProductId(user.value(), productId);
    }

    /** A page of the User's Wishlist, newest saved first. The cursor has already been checked by the caller. */
    @Transactional(readOnly = true)
    public KeysetPage<WishlistItemView> list(UserId user, KeysetPageRequest page) {
        // One row more than the page tells whether another page follows.
        Limit limit = Limit.of(page.size() + 1);
        List<WishlistItem> rows;
        if (page.cursor() == null) {
            rows = items.findByUserIdOrderByCreatedAtDescIdDesc(user.value(), limit);
        } else {
            WishlistCursor after = WishlistCursor.decode(page.cursor());
            rows = items.pageAfter(user.value(), after.createdAt(), after.id(), limit);
        }
        boolean more = rows.size() > page.size();
        List<WishlistItem> shown = more ? rows.subList(0, page.size()) : rows;
        @Nullable String next = more
                ? new WishlistCursor(
                                shown.getLast().getCreatedAt(), shown.getLast().getId())
                        .encode()
                : null;

        Map<UUID, WishlistProduct> products = catalog.wishlistProducts(
                shown.stream().map(WishlistItem::getProductId).toList());
        Map<ShopId, ShopSummary> shopsById = shops.shops(products.values().stream()
                .map(WishlistProduct::shopId)
                .distinct()
                .toList());
        Map<UUID, Integer> available = inventory.available(
                products.values().stream().flatMap(p -> p.variantIds().stream()).toList());
        return new KeysetPage<>(
                shown.stream()
                        .map(item -> view(item, products.get(item.getProductId()), shopsById, available))
                        .filter(Objects::nonNull)
                        .toList(),
                next);
    }

    /** Null for a Product or Shop that no longer exists, which cannot be shown. */
    private static @Nullable WishlistItemView view(
            WishlistItem item,
            @Nullable WishlistProduct product,
            Map<ShopId, ShopSummary> shopsById,
            Map<UUID, Integer> available) {
        ShopSummary shop = product == null ? null : shopsById.get(product.shopId());
        if (product == null || shop == null) {
            return null;
        }
        boolean inStock = product.variantIds().stream().anyMatch(v -> available.getOrDefault(v, 0) > 0);
        UnavailableReason reason = reasonOf(product, shop, inStock);
        return new WishlistItemView(
                product.productId(),
                product.slug(),
                product.name(),
                product.imageId(),
                product.minPrice(),
                product.maxPrice(),
                product.shopId().value(),
                shop.slug(),
                shop.name(),
                reason == null,
                reason,
                item.getCreatedAt());
    }

    /** The first reason that applies, or null when the Product can be bought. */
    private static @Nullable UnavailableReason reasonOf(WishlistProduct product, ShopSummary shop, boolean inStock) {
        if (!product.active()) {
            return UnavailableReason.PRODUCT_UNAVAILABLE;
        }
        if (!shop.active()) {
            return UnavailableReason.SHOP_UNAVAILABLE;
        }
        return inStock ? null : UnavailableReason.OUT_OF_STOCK;
    }
}
