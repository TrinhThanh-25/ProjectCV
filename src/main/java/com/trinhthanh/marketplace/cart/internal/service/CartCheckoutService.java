package com.trinhthanh.marketplace.cart.internal.service;

import com.trinhthanh.marketplace.cart.api.BuyNowBasket;
import com.trinhthanh.marketplace.cart.api.CartApi;
import com.trinhthanh.marketplace.cart.api.CheckoutCart;
import com.trinhthanh.marketplace.cart.api.CheckoutItem;
import com.trinhthanh.marketplace.cart.api.UnavailableReason;
import com.trinhthanh.marketplace.cart.internal.repository.CartItemRepository;
import com.trinhthanh.marketplace.cart.internal.repository.CartRepository;
import com.trinhthanh.marketplace.catalog.api.CartVariant;
import com.trinhthanh.marketplace.catalog.api.CatalogApi;
import com.trinhthanh.marketplace.identity.api.UserLockApi;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import com.trinhthanh.marketplace.promotion.api.Basket;
import com.trinhthanh.marketplace.promotion.api.Basket.ShopBasket;
import com.trinhthanh.marketplace.promotion.api.PromotionApi;
import com.trinhthanh.marketplace.promotion.api.Quote;
import com.trinhthanh.marketplace.promotion.api.Quote.Applied;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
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
    private final CatalogApi catalog;
    private final InventoryApi inventory;
    private final ShopApi shops;
    private final PromotionApi promotion;

    CartCheckoutService(
            CartItemRepository items,
            CartQueryService queries,
            UserLockApi userLock,
            CartRepository carts,
            CatalogApi catalog,
            InventoryApi inventory,
            ShopApi shops,
            PromotionApi promotion) {
        this.catalog = catalog;
        this.inventory = inventory;
        this.shops = shops;
        this.promotion = promotion;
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
    public BuyNowBasket buyNow(
            UserId buyer,
            UUID variantId,
            int quantity,
            @Nullable UUID shopVoucherId,
            @Nullable UUID platformVoucherId) {
        Money zero = Money.zero(Money.VND);
        CartVariant variant = catalog.cartVariants(List.of(variantId)).get(variantId);
        ShopSummary shop =
                variant == null ? null : shops.shops(List.of(variant.shopId())).get(variant.shopId());
        if (variant == null || shop == null) {
            return new BuyNowBasket(
                    new CheckoutCart(List.of(), Map.of(), null, zero), false, 0, null, null, List.of(), List.of());
        }
        int available = inventory.available(List.of(variantId)).getOrDefault(variantId, 0);
        @Nullable UnavailableReason reason = CartQueryService.reasonOf(variant, shop, available, quantity);
        CheckoutItem item = new CheckoutItem(
                null,
                variantId,
                variant.productId(),
                variant.shopId(),
                variant.productName(),
                variant.optionValues(),
                variant.imageId(),
                variant.price(),
                quantity,
                reason);
        boolean ownShop = shop.owner().equals(buyer);
        if (ownShop
                || reason == UnavailableReason.PRODUCT_UNAVAILABLE
                || reason == UnavailableReason.SHOP_UNAVAILABLE) {
            return new BuyNowBasket(
                    new CheckoutCart(List.of(item), Map.of(), null, zero),
                    ownShop,
                    available,
                    shop,
                    variant.productSlug(),
                    List.of(),
                    List.of());
        }
        if (shopVoucherId != null) {
            promotion.requireOfScope(shopVoucherId, shop.id());
        }
        if (platformVoucherId != null) {
            promotion.requireOfScope(platformVoucherId, null);
        }
        Money line = reason == null ? item.unitPrice().multiply(quantity) : zero;
        Quote quote = promotion.quote(
                buyer, new Basket(List.of(new ShopBasket(shop.id(), line, shopVoucherId)), platformVoucherId));
        Quote.ShopQuote shopQuote = quote.shops().get(0);
        Map<ShopId, Quote.Applied> shopVouchers =
                shopQuote.applied() == null ? Map.of() : Map.of(shop.id(), shopQuote.applied());
        return new BuyNowBasket(
                new CheckoutCart(List.of(item), shopVouchers, quote.platform(), quote.platformDiscount()),
                false,
                available,
                shop,
                variant.productSlug(),
                shopQuote.offers(),
                quote.wallet());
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
