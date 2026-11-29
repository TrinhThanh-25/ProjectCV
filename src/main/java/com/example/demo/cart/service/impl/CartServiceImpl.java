package com.example.demo.cart.service.impl;

import com.example.demo.cart.converter.CartConverter;
import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest;
import com.example.demo.cart.dto.request.ChangeCartItemVariantRequest;
import com.example.demo.cart.dto.response.ChangeCartItemVariantResponse;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.dto.request.CartShopVoucherRequest;
import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.cart.dto.request.SelectionRequest;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.cart.dto.response.CartShopResponse;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.repository.CartRepository;
import com.example.demo.cart.service.CartItemService;
import com.example.demo.cart.service.CartService;
import com.example.demo.cart.service.CartShopVoucherService;
import com.example.demo.cart.validator.CartValidator;
import com.example.demo.cart.validator.CartVoucherValidator;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.service.ProductVariantService;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.service.CheckoutService;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.service.PlatformVoucherService;
import com.example.demo.promotion.service.ShopVoucherService;
import com.example.demo.promotion.service.UserPlatformVoucherService;
import com.example.demo.user.entity.Address;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.AddressService;
import com.example.demo.user.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
@RequiredArgsConstructor
public class CartServiceImpl implements CartService {

    @PersistenceContext
    private EntityManager entityManager;

    private final CartVoucherValidator cartVoucherValidator;
    private final CartRepository cartRepository;
    private final UserService userService;
    private final CartItemService cartItemService;
    private final ProductVariantService productVariantService;
    private final CartConverter cartConverter;
    private final PlatformVoucherService platformVoucherService;
    private final ShopVoucherService shopVoucherService;
    private final UserPlatformVoucherService userPlatformVoucherService;
    private final AddressService addressService;
    private final CartShopVoucherService cartShopVoucherService;
    private final CheckoutService checkoutService;
    private final CartValidator cartValidator;

    @Override
    @Transactional
    public CartResponse getCart(Long userId) {
        Cart cart = getCartEntity(userId);
        return buildCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse addCartItem(Long userId, CartItemRequest request) {
        Cart cart = getCartEntityForUpdate(userId);
        ProductVariant variant = productVariantService.getProductVariantEntity(
            request.getProductVariantId()
        );
        cartItemService.addCartItem(cart, variant, request);
        return buildCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse updateCartItemQuantity(Long userId, Long itemId, UpdateCartItemQuantityRequest request) {
        Cart cart = getCartEntityForUpdate(userId);
        cartItemService.updateQuantity(cartItemService.getCartItemEntity(userId, itemId), request.getQuantity());
        return buildCartResponse(cart);
    }

    @Override
    @Transactional
    public ChangeCartItemVariantResponse changeCartItemVariant(Long userId, Long itemId,
        ChangeCartItemVariantRequest request) {
        Cart cart = getCartEntityForUpdate(userId);
        CartItem result = cartItemService.changeVariant(cartItemService.getCartItemEntity(userId, itemId),
            request.getTargetProductVariantId());
        return new ChangeCartItemVariantResponse(itemId, result.getId(), !itemId.equals(result.getId()),
            buildCartResponse(cart));
    }

    @Override
    @Transactional
    public void deleteCartItem(Long userId, Long itemId) {
        getCartEntityForUpdate(userId);
        CartItem cartItem = cartItemService.getCartItemEntity(userId, itemId);
        cartItemService.deleteCartItem(cartItem);
    }

    @Override
    @Transactional
    public CartResponse updateItemSelection(Long userId, Long itemId, SelectionRequest request) {
        Cart cart = getCartEntityForUpdate(userId);
        CartItem cartItem = cartItemService.getCartItemEntity(userId, itemId);
        cartItem.setIsSelected(request.getSelected());
        return buildCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse updateAllSelections(Long userId, SelectionRequest request) {
        Cart cart = getCartEntityForUpdate(userId);
        for (CartItem item : cart.getCartItems()) {
            item.setIsSelected(request.getSelected());
        }
        return buildCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse applyPlatformVoucher(Long userId, CartPlatformVoucherRequest request) {
        Cart cart = getCartEntityForUpdate(userId);
        UserPlatformVoucher userPlatformVoucher =
            userPlatformVoucherService.getUserPlatformVoucherEntity(
                userId,
                request.getPlatformVoucherId()
            );
        PlatformVoucher voucher = userPlatformVoucher.getPlatformVoucher();
        if (isPlatformVoucherEligible(cart, voucher)) {
            cart.setPlatformVoucher(voucher);
        }
        return buildCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse removePlatformVoucher(Long userId) {
        Cart cart = getCartEntityForUpdate(userId);
        cart.setPlatformVoucher(null);
        return buildCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse applyShopVoucher(Long userId, Long shopId, CartShopVoucherRequest request) {
        Cart cart = getCartEntityForUpdate(userId);
        ShopVoucher shopVoucher = shopVoucherService.getShopVoucherEntity(
            shopId,
            request.getShopVoucherId()
        );
        if (isShopVoucherEligible(cart, shopVoucher)) {
            cartShopVoucherService.removeExistingShopVoucherForShop(cart, shopId);
            cartShopVoucherService.applyShopVoucherToCart(cart, shopVoucher);
        }
        return buildCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse removeShopVoucher(Long userId, Long shopId) {
        Cart cart = getCartEntityForUpdate(userId);
        cartShopVoucherService.removeExistingShopVoucherForShop(cart, shopId);
        return buildCartResponse(cart);
    }

    @Override
    @Transactional
    public void createCartForUser(User user) {
        getCartEntity(user.getId());
    }

    @Override
    @Transactional
    public CartResponse checkout(Long userId, CheckoutRequest checkoutRequest) {
        Cart cart = lockCheckoutResources(userId);
        List<CartItem> selectedItems = getSelectedCartItemsEntity(cart);
        Address deliveryAddress = addressService.getAddressEntity(
            userId,
            checkoutRequest.getAddressId()
        );

        Checkout checkout = checkoutService.createCheckout(cart, checkoutRequest, deliveryAddress);

        reserveOrderStock(checkout);
        removeCheckedOutItems(cart, selectedItems, checkout);
        cartRepository.saveAndFlush(cart);
        return buildCartResponse(cart);
    }

    private Cart lockCheckoutResources(Long userId) {
        Cart cart = getCartEntityForUpdate(userId);
        List<CartItem> selectedItems = getSelectedCartItemsEntity(cart);
        cartValidator.validateCartForCheckout(selectedItems);

        // Acquire shared resources in one order before calculating or consuming them.
        PlatformVoucher platformVoucher = cart.getPlatformVoucher();
        if (platformVoucher != null && platformVoucher.getUsageLimit() != null) {
            platformVoucherService.getPlatformVoucherEntityForUpdate(platformVoucher.getId());
        }
        List<Long> shopIds = selectedItems
            .stream()
            .map(item -> item.getProductVariant().getProduct().getShop().getId())
            .distinct()
            .toList();
        cart.getShopVouchers()
            .stream()
            .map(selection -> selection.getShopVoucher())
            .filter(voucher -> shopIds.contains(voucher.getShop().getId()))
            .filter(voucher -> voucher.getUsageLimit() != null)
            .distinct()
            .sorted(Comparator.comparing(ShopVoucher::getId))
            .forEach(voucher ->
                shopVoucherService.getShopVoucherEntityForUpdate(
                    voucher.getShop().getId(),
                    voucher.getId()
                )
            );
        if (platformVoucher != null) {
            userPlatformVoucherService.getUserPlatformVoucherEntityForUpdate(
                cart.getUser().getId(),
                platformVoucher.getId()
            );
        }
        productVariantService.lockStock(
            selectedItems.stream().map(item -> item.getProductVariant().getId()).toList()
        );
        return cart;
    }

    private List<CartItem> getSelectedCartItemsEntity(Cart cart) {
        return cart.getCartItems()
            .stream()
            .filter(item -> Boolean.TRUE.equals(item.getIsSelected()))
            .toList();
    }

    private void reserveOrderStock(Checkout checkout) {
        // Reserve the placed order snapshots before removing any selected cart item.
        for (Order order : checkout.getOrders()) {
            for (OrderItem item : order.getOrderItems()) {
                productVariantService.reserveStock(
                    item.getProductVariant().getId(),
                    item.getQuantity()
                );
            }
        }
    }

    private void removeCheckedOutItems(Cart cart, List<CartItem> selectedItems, Checkout checkout) {
        for (CartItem item : selectedItems) {
            cartItemService.deleteCartItem(item);
        }
        checkout
            .getOrders()
            .stream()
            .map(order -> order.getShop().getId())
            .distinct()
            .forEach(shopId ->
                cartShopVoucherService.removeExistingShopVoucherForShop(cart, shopId)
            );
        cart.setPlatformVoucher(null);
    }

    private Cart getCartEntity(Long userId) {
        userService.getUserEntity(userId);
        Cart cart = cartRepository.findByUserId(userId).orElseGet(() -> createCartEntity(userId));
        // Fetch the second bag separately; the persistence context reuses the same cart.
        cartRepository.findWithShopVouchersById(cart.getId());
        return cart;
    }

    private Cart getCartEntityForUpdate(Long userId) {
        userService.getUserEntity(userId);
        Cart cart = cartRepository
            .findForUpdateByUserId(userId)
            .orElseGet(() -> createCartEntity(userId));
        entityManager.refresh(cart);
        // Fetch associations after the repository has acquired the common Cart lock.
        cartRepository.findByUserId(userId);
        cartRepository.findWithShopVouchersById(cart.getId());
        return cart;
    }

    private Cart createCartEntity(Long userId) {
        User user = userService.getUserEntityForUpdate(userId);
        // Recheck after waiting for User: the missing Cart row itself cannot be locked.
        return cartRepository.findForUpdateByUserId(userId).orElseGet(() -> {
            Cart cart = new Cart();
            cart.setUser(user);
            return cartRepository.save(cart);
        });
    }

    private CartResponse buildCartResponse(Cart cart) {
        List<Long> shopVoucherIds = cart
            .getShopVouchers()
            .stream()
            .map(selection -> selection.getShopVoucher().getId())
            .distinct()
            .toList();
        Map<Long, Long> shopUsageCounts = shopVoucherService.getRedemptionCounts(shopVoucherIds);
        PlatformVoucher voucher = cart.getPlatformVoucher();
        UserPlatformVoucher allocation =
            voucher == null
                ? null
                : userPlatformVoucherService
                      .getUserPlatformVoucherAllocationEntity(
                          cart.getUser().getId(),
                          voucher.getId()
                      )
                      .orElse(null);
        long platformUsageCount =
            voucher == null
                ? 0L
                : platformVoucherService
                      .getRedemptionCounts(List.of(voucher.getId()))
                      .getOrDefault(voucher.getId(), 0L);
        return cartConverter.toResponse(cart, allocation, shopUsageCounts, platformUsageCount);
    }

    private boolean isPlatformVoucherEligible(Cart cart, PlatformVoucher voucher) {
        CartResponse response = buildCartResponse(cart);
        BigDecimal subtotal = response
            .getMerchandiseTotal()
            .subtract(response.getShopDiscountTotal());
        UserPlatformVoucher allocation = userPlatformVoucherService.getUserPlatformVoucherEntity(
            cart.getUser().getId(),
            voucher.getId()
        );
        long usedCount = platformVoucherService
            .getRedemptionCounts(List.of(voucher.getId()))
            .getOrDefault(voucher.getId(), 0L);
        return cartVoucherValidator.validatePlatformEligibility(
            subtotal,
            voucher,
            allocation,
            usedCount
        );
    }

    private boolean isShopVoucherEligible(Cart cart, ShopVoucher voucher) {
        CartResponse response = buildCartResponse(cart);
        BigDecimal subtotal = response
            .getShops()
            .stream()
            .filter(shop -> Objects.equals(shop.getShopId(), voucher.getShop().getId()))
            .map(CartShopResponse::getSubtotal)
            .findFirst()
            .orElse(BigDecimal.ZERO);
        long usedCount = shopVoucherService
            .getRedemptionCounts(List.of(voucher.getId()))
            .getOrDefault(voucher.getId(), 0L);
        return cartVoucherValidator.validateShopEligibility(subtotal, voucher, usedCount);
    }
}
