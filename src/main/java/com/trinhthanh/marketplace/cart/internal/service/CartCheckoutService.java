package com.trinhthanh.marketplace.cart.internal.service;

import com.trinhthanh.marketplace.cart.api.CartApi;
import com.trinhthanh.marketplace.cart.api.CheckoutItem;
import com.trinhthanh.marketplace.cart.internal.repository.CartItemRepository;
import com.trinhthanh.marketplace.identity.api.UserLockApi;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The Cart as checkout sees it. It reads through {@link CartQueryService}, so checkout and the Cart page agree. */
@Service
class CartCheckoutService implements CartApi {

    private final CartItemRepository items;
    private final CartQueryService queries;
    private final UserLockApi userLock;

    CartCheckoutService(CartItemRepository items, CartQueryService queries, UserLockApi userLock) {
        this.items = items;
        this.queries = queries;
        this.userLock = userLock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<CheckoutItem> selectedForCheckout(UserId user) {
        userLock.lockUser(user);
        return queries.cart(user).shops().stream()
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
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void remove(UserId user, Collection<UUID> cartItemIds) {
        items.deleteByUserIdAndIdIn(user.value(), cartItemIds);
    }
}
