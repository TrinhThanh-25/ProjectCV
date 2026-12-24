package com.trinhthanh.marketplace.cart.internal.service;

import com.trinhthanh.marketplace.cart.api.UnavailableReason;
import com.trinhthanh.marketplace.cart.internal.entity.Cart;
import com.trinhthanh.marketplace.cart.internal.entity.CartItem;
import com.trinhthanh.marketplace.cart.internal.repository.CartItemRepository;
import com.trinhthanh.marketplace.cart.internal.repository.CartRepository;
import com.trinhthanh.marketplace.catalog.api.CartVariant;
import com.trinhthanh.marketplace.catalog.api.CatalogApi;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import com.trinhthanh.marketplace.promotion.api.Basket;
import com.trinhthanh.marketplace.promotion.api.Basket.ShopBasket;
import com.trinhthanh.marketplace.promotion.api.PromotionApi;
import com.trinhthanh.marketplace.promotion.api.Quote;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds the Cart for every response. It reads Product, Shop and Stock through their modules' APIs at request time, never
 * from a projection, so it is never stale: one query for the items and one batch call each, whatever the number of items.
 */
@Service
public class CartQueryService {

    private final CartItemRepository items;
    private final CatalogApi catalog;
    private final InventoryApi inventory;
    private final ShopApi shops;
    private final CartRepository carts;
    private final PromotionApi promotion;

    CartQueryService(
            CartItemRepository items,
            CatalogApi catalog,
            InventoryApi inventory,
            ShopApi shops,
            CartRepository carts,
            PromotionApi promotion) {
        this.items = items;
        this.carts = carts;
        this.promotion = promotion;
        this.catalog = catalog;
        this.inventory = inventory;
        this.shops = shops;
    }

    /** The caller's Cart. A User with no items gets no Shops and zero totals. */
    @Transactional(readOnly = true)
    public CartView cart(UserId user) {
        List<CartItem> mine = items.findByUserId(user.value()).stream()
                .sorted(Comparator.comparing(CartItem::getCreatedAt)
                        .thenComparing(CartItem::getId)
                        .reversed())
                .toList();
        List<UUID> variantIds = mine.stream().map(CartItem::getVariantId).toList();
        Map<UUID, CartVariant> variants = catalog.cartVariants(variantIds);
        Map<UUID, Integer> available = inventory.available(variantIds);
        Map<ShopId, ShopSummary> shopsById = shops.shops(
                variants.values().stream().map(CartVariant::shopId).distinct().toList());

        // Items are newest first, so inserting a Shop at its first item orders the Shops by their newest item.
        Map<ShopId, List<CartView.Item>> grouped = new LinkedHashMap<>();
        for (CartItem item : mine) {
            CartVariant variant = variants.get(item.getVariantId());
            ShopSummary shop = variant == null ? null : shopsById.get(variant.shopId());
            if (variant == null || shop == null) {
                continue; // a Variant or Shop that no longer exists cannot be shown
            }
            int stock = available.getOrDefault(item.getVariantId(), 0);
            grouped.computeIfAbsent(variant.shopId(), id -> new ArrayList<>()).add(view(item, variant, shop, stock));
        }

        List<CartView.ShopGroup> groups = new ArrayList<>();
        Money total = Money.zero(Money.VND);
        int count = 0;
        int quantity = 0;
        for (Map.Entry<ShopId, List<CartView.Item>> entry : grouped.entrySet()) {
            ShopSummary shop = Objects.requireNonNull(shopsById.get(entry.getKey()));
            Money subtotal = Money.zero(Money.VND);
            for (CartView.Item item : entry.getValue()) {
                if (item.selected() && item.purchasable()) {
                    subtotal = subtotal.add(item.lineTotal());
                    count++;
                    quantity += item.quantity();
                }
            }
            total = total.add(subtotal);
            groups.add(new CartView.ShopGroup(
                    entry.getKey().value(), shop.name(), shop.slug(), entry.getValue(), subtotal, null, List.of()));
        }

        Optional<Cart> header = carts.findByUserId(user.value());
        Map<UUID, UUID> shopVouchers = new HashMap<>();
        header.ifPresent(
                cart -> cart.getShopVouchers().forEach(v -> shopVouchers.put(v.getShopId(), v.getVoucherId())));
        Quote quote = promotion.quote(
                user,
                new Basket(
                        groups.stream()
                                .map(g -> new ShopBasket(
                                        new ShopId(g.shopId()), g.subtotal(), shopVouchers.get(g.shopId())))
                                .toList(),
                        header.map(Cart::getPlatformVoucherId).orElse(null)));
        List<CartView.ShopGroup> priced = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            CartView.ShopGroup g = groups.get(i);
            Quote.ShopQuote q = quote.shops().get(i);
            priced.add(new CartView.ShopGroup(
                    g.shopId(), g.name(), g.slug(), g.items(), g.subtotal(), q.applied(), q.offers()));
        }
        Money subtotal = total.subtract(quote.shopDiscountTotal()).subtract(quote.platformDiscount());
        return new CartView(
                priced,
                count,
                quantity,
                total,
                quote.platform(),
                quote.wallet(),
                quote.shopDiscountTotal(),
                quote.platformDiscount(),
                subtotal);
    }

    private static CartView.Item view(CartItem item, CartVariant variant, ShopSummary shop, int available) {
        @Nullable UnavailableReason reason = reasonOf(variant, shop, available, item.getQuantity());
        return new CartView.Item(
                item.getId(),
                variant.variantId(),
                variant.productId(),
                variant.productName(),
                variant.productSlug(),
                variant.optionValues(),
                variant.imageId(),
                variant.price(),
                variant.price().multiply(item.getQuantity()),
                item.getQuantity(),
                available,
                item.isSelected(),
                reason == null,
                reason,
                item.getCreatedAt());
    }

    /** The first reason that applies, or null when the item can be bought. */
    private static @Nullable UnavailableReason reasonOf(
            CartVariant variant, ShopSummary shop, int available, int quantity) {
        if (!variant.productActive()) {
            return UnavailableReason.PRODUCT_UNAVAILABLE;
        }
        if (!shop.active()) {
            return UnavailableReason.SHOP_UNAVAILABLE;
        }
        if (available <= 0) {
            return UnavailableReason.OUT_OF_STOCK;
        }
        return quantity > available ? UnavailableReason.EXCEEDS_STOCK : null;
    }
}
