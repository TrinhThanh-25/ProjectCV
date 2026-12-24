package com.trinhthanh.marketplace.cart.internal.service;

import com.trinhthanh.marketplace.cart.exception.CartErrorCode;
import com.trinhthanh.marketplace.cart.internal.entity.Cart;
import com.trinhthanh.marketplace.cart.internal.repository.CartRepository;
import com.trinhthanh.marketplace.identity.api.UserLockApi;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.promotion.api.PromotionApi;
import com.trinhthanh.marketplace.promotion.api.Target;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies and removes the vouchers of a Cart. Like every Cart write it locks the caller's User row first. Applying
 * stores the same state however often it repeats, and a removal of nothing succeeds, so none of it takes an
 * {@code Idempotency-Key} (vouchers NFR 9).
 */
@Service
public class CartVoucherService {

    private final CartRepository carts;
    private final CartQueryService queries;
    private final PromotionApi promotion;
    private final UserLockApi userLock;

    CartVoucherService(CartRepository carts, CartQueryService queries, PromotionApi promotion, UserLockApi userLock) {
        this.carts = carts;
        this.queries = queries;
        this.promotion = promotion;
        this.userLock = userLock;
    }

    /** Applies a Platform voucher from the wallet, on the selected merchandise less the shop discounts. */
    @Transactional
    public CartView applyPlatform(UserId user, UUID voucherId) {
        userLock.lockUser(user);
        CartView cart = queries.cart(user);
        promotion.checkApplicable(
                user, voucherId, new Target(null, cart.merchandiseTotal().subtract(cart.shopDiscountTotal())));
        header(user).applyPlatform(voucherId);
        carts.flush();
        return queries.cart(user);
    }

    @Transactional
    public CartView removePlatform(UserId user) {
        userLock.lockUser(user);
        carts.findByUserId(user.value()).ifPresent(Cart::removePlatform);
        carts.flush();
        return queries.cart(user);
    }

    /** Applies one of the Shop's own vouchers to the Shop's selected merchandise. */
    @Transactional
    public CartView applyShop(UserId user, UUID shopId, UUID voucherId) {
        userLock.lockUser(user);
        CartView.ShopGroup group = queries.cart(user).shops().stream()
                .filter(g -> g.shopId().equals(shopId))
                .findFirst()
                .orElseThrow(() -> new DomainException(CartErrorCode.CART_SHOP_NOT_IN_CART));
        promotion.checkApplicable(user, voucherId, new Target(new ShopId(shopId), group.subtotal()));
        header(user).applyShop(shopId, voucherId);
        carts.flush();
        return queries.cart(user);
    }

    @Transactional
    public CartView removeShop(UserId user, UUID shopId) {
        userLock.lockUser(user);
        carts.findByUserId(user.value()).ifPresent(cart -> cart.removeShop(shopId));
        carts.flush();
        return queries.cart(user);
    }

    /** The User's Cart header, created on first use. The User row lock makes the creation race-free. */
    private Cart header(UserId user) {
        return carts.findByUserId(user.value()).orElseGet(() -> carts.save(Cart.create(user.value())));
    }
}
