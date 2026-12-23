package com.trinhthanh.marketplace.cart.internal.service;

import com.trinhthanh.marketplace.cart.exception.CartErrorCode;
import com.trinhthanh.marketplace.cart.internal.entity.CartItem;
import com.trinhthanh.marketplace.cart.internal.repository.CartItemRepository;
import com.trinhthanh.marketplace.catalog.api.CartVariant;
import com.trinhthanh.marketplace.catalog.api.CatalogApi;
import com.trinhthanh.marketplace.identity.api.UserLockApi;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Changes to a User's Cart. Every write locks the caller's User row first, before any read of {@code cart_items}:
 * that makes the item cap and the one-item-per-Variant rule firm (concurrency.md#conditional-updates). The stock check
 * is advisory, because it reads available Stock without holding it; checkout reserves and checks again. Nothing here
 * logs the Cart's contents.
 */
@Service
public class CartService {

    /** The most items one Cart holds. */
    static final int MAX_ITEMS = 100;

    private final CartItemRepository items;
    private final CartQueryService queries;
    private final CatalogApi catalog;
    private final InventoryApi inventory;
    private final ShopApi shops;
    private final UserLockApi userLock;

    CartService(
            CartItemRepository items,
            CartQueryService queries,
            CatalogApi catalog,
            InventoryApi inventory,
            ShopApi shops,
            UserLockApi userLock) {
        this.items = items;
        this.queries = queries;
        this.catalog = catalog;
        this.inventory = inventory;
        this.shops = shops;
        this.userLock = userLock;
    }

    /**
     * Adds {@code quantity} of a Variant. A Variant already in the Cart gains the quantity and keeps its selection and
     * place. The result is checked against what is available.
     */
    @Transactional
    public CartView add(UserId user, UUID variantId, int quantity) {
        userLock.lockUser(user);
        CartVariant variant = catalog.cartVariants(List.of(variantId)).get(variantId);
        ShopSummary shop =
                variant == null ? null : shops.shops(List.of(variant.shopId())).get(variant.shopId());
        if (variant == null || !variant.productActive() || shop == null || !shop.active()) {
            throw new DomainException(CartErrorCode.CART_VARIANT_UNAVAILABLE);
        }
        if (shop.owner().equals(user)) {
            throw new DomainException(CartErrorCode.CART_OWN_PRODUCT);
        }
        int available = inventory.available(List.of(variantId)).getOrDefault(variantId, 0);
        if (available <= 0) {
            throw new DomainException(CartErrorCode.CART_VARIANT_OUT_OF_STOCK);
        }
        Optional<CartItem> existing = items.findByUserIdAndVariantId(user.value(), variantId);
        // The User row lock taken above is what makes this count firm: no other add can slip in between the count and
        // the save.
        if (existing.isEmpty() && items.countByUserId(user.value()) >= MAX_ITEMS) {
            throw new DomainException(CartErrorCode.CART_FULL);
        }
        long total = (long) quantity + existing.map(CartItem::getQuantity).orElse(0);
        if (total > available) {
            throw new DomainException(CartErrorCode.CART_QUANTITY_EXCEEDS_STOCK);
        }
        if (existing.isPresent()) {
            existing.get().setQuantity((int) total);
        } else {
            items.save(CartItem.create(user.value(), variantId, quantity));
        }
        items.flush();
        return queries.cart(user);
    }

    /**
     * Sets an item's quantity. Only a raise reads available Stock; a lowering always works, so it clears
     * {@code EXCEEDS_STOCK}.
     */
    @Transactional
    public CartView setQuantity(UserId user, UUID itemId, int quantity) {
        userLock.lockUser(user);
        CartItem item = owned(user, itemId);
        if (quantity > item.getQuantity()) {
            UUID variantId = item.getVariantId();
            if (quantity > inventory.available(List.of(variantId)).getOrDefault(variantId, 0)) {
                throw new DomainException(CartErrorCode.CART_QUANTITY_EXCEEDS_STOCK);
            }
        }
        item.setQuantity(quantity);
        items.flush();
        return queries.cart(user);
    }

    /**
     * Switches an item to another Variant of the same Product. The same Variant changes nothing. When the Cart already
     * holds the target, that item stays as it is and this one is deleted; otherwise this one moves to the target at
     * quantity 1, keeping its ID, selection and added time.
     */
    @Transactional
    public CartView changeVariant(UserId user, UUID itemId, UUID targetId) {
        userLock.lockUser(user);
        CartItem item = owned(user, itemId);
        if (item.getVariantId().equals(targetId)) {
            return queries.cart(user);
        }
        Map<UUID, CartVariant> variants = catalog.cartVariants(List.of(item.getVariantId(), targetId));
        CartVariant current = variants.get(item.getVariantId());
        CartVariant target = variants.get(targetId);
        if (current == null || target == null || !current.productId().equals(target.productId())) {
            throw new DomainException(CartErrorCode.CART_VARIANT_OF_OTHER_PRODUCT);
        }
        ShopSummary shop = shops.shops(List.of(target.shopId())).get(target.shopId());
        if (!target.productActive() || shop == null || !shop.active()) {
            throw new DomainException(CartErrorCode.CART_VARIANT_UNAVAILABLE);
        }
        if (inventory.available(List.of(targetId)).getOrDefault(targetId, 0) <= 0) {
            throw new DomainException(CartErrorCode.CART_VARIANT_OUT_OF_STOCK);
        }
        if (items.findByUserIdAndVariantId(user.value(), targetId).isPresent()) {
            items.delete(item);
        } else {
            item.switchVariant(targetId);
        }
        items.flush();
        return queries.cart(user);
    }

    /** Hard-deletes an item (persistence.md: a Cart item has no history worth keeping). */
    @Transactional
    public void remove(UserId user, UUID itemId) {
        userLock.lockUser(user);
        items.delete(owned(user, itemId));
        items.flush();
    }

    @Transactional
    public CartView select(UserId user, UUID itemId, boolean selected) {
        userLock.lockUser(user);
        owned(user, itemId).setSelected(selected);
        items.flush();
        return queries.cart(user);
    }

    /** Sets every item; a Cart with no items is fine. */
    @Transactional
    public CartView selectAll(UserId user, boolean selected) {
        userLock.lockUser(user);
        items.findByUserId(user.value()).forEach(item -> item.setSelected(selected));
        items.flush();
        return queries.cart(user);
    }

    /** Another User's item is not found, exactly like an unknown one. */
    private CartItem owned(UserId user, UUID itemId) {
        return items.findByIdAndUserId(itemId, user.value())
                .orElseThrow(() -> new DomainException(CartErrorCode.CART_ITEM_NOT_FOUND));
    }
}
