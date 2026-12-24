package com.trinhthanh.marketplace.cart.internal.service;

import com.trinhthanh.marketplace.cart.api.CartApi;
import com.trinhthanh.marketplace.cart.api.CheckoutCart;
import com.trinhthanh.marketplace.cart.api.CheckoutItem;
import com.trinhthanh.marketplace.cart.internal.repository.CartItemRepository;
import com.trinhthanh.marketplace.cart.internal.repository.CartRepository;
import com.trinhthanh.marketplace.identity.api.UserLockApi;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.promotion.api.Quote.Applied;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The Cart as checkout sees it. It reads through {@link CartQueryService}, so checkout and the Cart page agree. */
@Service
class CartCheckoutService implements CartApi {

    private final CartItemRepository items;
    private final CartQueryService queries;
    private final UserLockApi userLock;
    private final CartRepository carts;

    CartCheckoutService(
            CartItemRepository items, CartQueryService queries, UserLockApi userLock, CartRepository carts) {
        this.carts = carts;
        this.items = items;
        this.queries = queries;
        this.userLock = userLock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public CheckoutCart selectedForCheckout(UserId user) {
        userLock.lockUser(user);
        CartView cart = queries.cart(user);
        List<CheckoutItem> selected = cart.shops().stream()
                .flatMap(shop -> shop.items().stream()
                        .filter(CartView.Item::selected)
                        .map(item -> new CheckoutItem(
                                item.itemId(),
                                item.variantId(),
                                item.productId(),
                                new ShopId(shop.shopId()),
                                item.productName(),
                                item.optionValues(),
                                item.imageId(),
                                item.unitPrice(),
                                item.quantity(),
                                item.unavailableReason())))
                .toList();
        Map<ShopId, Applied> shopVouchers = new HashMap<>();
        for (CartView.ShopGroup shop : cart.shops()) {
            Applied voucher = shop.voucher();
            if (voucher != null) {
                shopVouchers.put(new ShopId(shop.shopId()), voucher);
            }
        }
        return new CheckoutCart(selected, shopVouchers, cart.platformVoucher(), cart.platformDiscount());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void remove(UserId user, Collection<UUID> cartItemIds, Collection<ShopId> checkedOutShops) {
        items.deleteByUserIdAndIdIn(user.value(), cartItemIds);
        carts.findByUserId(user.value())
                .ifPresent(cart -> cart.clearAfterCheckout(
                        checkedOutShops.stream().map(ShopId::value).collect(Collectors.toSet())));
    }
}
