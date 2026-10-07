package com.example.demo.cart.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.example.demo.cart.converter.CartConverter;
import com.example.demo.cart.converter.CartItemConverter;
import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.CartItemSelectionRequest;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.dto.request.CartSelectionRequest;
import com.example.demo.cart.dto.request.CartShopVoucherRequest;
import com.example.demo.cart.dto.response.CartItemResponse;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.cart.dto.response.CartShopResponse;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.entity.CartShopVoucher;
import com.example.demo.cart.repository.CartItemRepository;
import com.example.demo.cart.repository.CartRepository;
import com.example.demo.cart.repository.CartShopVoucherRepository;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.service.ProductVariantService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.service.VoucherService;
import com.example.demo.shop.entity.Shop;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserAccountService;

@Service
public class CartServiceImpl implements CartService {
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final CartShopVoucherRepository cartShopVoucherRepository;
    private final ProductVariantService productVariantService;
    private final VoucherService voucherService;
    private final UserAccountService userAccountService;
    private final CartConverter cartConverter;
    private final CartItemConverter cartItemConverter;

    public CartServiceImpl(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            CartShopVoucherRepository cartShopVoucherRepository,
            ProductVariantService productVariantService,
            VoucherService voucherService,
            UserAccountService userAccountService,
            CartConverter cartConverter,
            CartItemConverter cartItemConverter) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.cartShopVoucherRepository = cartShopVoucherRepository;
        this.productVariantService = productVariantService;
        this.voucherService = voucherService;
        this.userAccountService = userAccountService;
        this.cartConverter = cartConverter;
        this.cartItemConverter = cartItemConverter;
    }

    @Override
    public CartResponse getCart(Long userId) {
        return buildCartResponse(getOrCreateCart(userId));
    }

    @Override
    public CartResponse addCartItem(Long userId, CartItemRequest request) {
        Cart cart = getOrCreateCart(userId);
        ProductVariant variant = productVariantService.getPurchasableVariant(request.getProductVariantId());
        productVariantService.validateQuantity(variant, request.getQuantity());

        CartItem item = cartItemRepository
                .findByCartUserIdAndProductVariantId(userId, variant.getId())
                .orElseGet(() -> createCartItem(cart, variant));
        int oldQuantity = item.getId() == null || item.getQuantity() == null ? 0 : item.getQuantity();
        int newQuantity = oldQuantity + request.getQuantity();
        productVariantService.validateQuantity(variant, newQuantity);
        item.setQuantity(newQuantity);
        item.setIsSelected(true);
        cartItemRepository.save(item);
        return buildCartResponse(cart);
    }

    @Override
    public CartResponse updateCartItem(Long userId, Long itemId, CartItemRequest request) {
        CartItem item = getCartItem(userId, itemId);
        Cart cart = item.getCart();
        ProductVariant variant = productVariantService.getPurchasableVariant(request.getProductVariantId());
        productVariantService.validateQuantity(variant, request.getQuantity());

        CartItem duplicate = cartItemRepository
                .findByCartUserIdAndProductVariantId(userId, variant.getId())
                .filter(existing -> !existing.getId().equals(itemId))
                .orElse(null);
        if (duplicate != null) {
            int mergedQuantity = duplicate.getQuantity() + request.getQuantity();
            productVariantService.validateQuantity(variant, mergedQuantity);
            duplicate.setQuantity(mergedQuantity);
            duplicate.setIsSelected(
                    Boolean.TRUE.equals(duplicate.getIsSelected())
                            || Boolean.TRUE.equals(item.getIsSelected())
            );
            cartItemRepository.save(duplicate);
            cartItemRepository.delete(item);
        } else {
            item.setProductVariant(variant);
            item.setQuantity(request.getQuantity());
            cartItemRepository.save(item);
        }
        removeUnusedShopVouchers(cart);
        return buildCartResponse(cart);
    }

    @Override
    public CartResponse deleteCartItem(Long userId, Long itemId) {
        CartItem item = getCartItem(userId, itemId);
        Cart cart = item.getCart();
        cartItemRepository.delete(item);
        cartItemRepository.flush();
        removeUnusedShopVouchers(cart);
        return buildCartResponse(cart);
    }

    @Override
    public CartResponse updateItemSelection(
            Long userId,
            Long itemId,
            CartItemSelectionRequest request) {
        CartItem item = getCartItem(userId, itemId);
        item.setIsSelected(request.getSelected());
        cartItemRepository.save(item);
        return buildCartResponse(item.getCart());
    }

    @Override
    public CartResponse updateAllSelections(Long userId, CartSelectionRequest request) {
        Cart cart = getOrCreateCart(userId);
        List<CartItem> items = cartItemRepository.findByCartUserId(userId);
        for (CartItem item : items) {
            item.setIsSelected(Boolean.TRUE.equals(request.getSelected()) && isPurchasable(item));
        }
        cartItemRepository.saveAll(items);
        return buildCartResponse(cart);
    }

    @Override
    public CartResponse applyPlatformVoucher(Long userId, CartPlatformVoucherRequest request) {
        Cart cart = getOrCreateCart(userId);
        PlatformVoucher voucher = voucherService.getAvailablePlatformVoucher(
                userId,
                request.getPlatformVoucherId()
        );
        validatePlatformVoucherMinimumSpend(cart, voucher);
        cart.setPlatformVoucher(voucher);
        cartRepository.save(cart);
        return buildCartResponse(cart);
    }

    @Override
    public CartResponse removePlatformVoucher(Long userId) {
        Cart cart = getOrCreateCart(userId);
        cart.setPlatformVoucher(null);
        cartRepository.save(cart);
        return buildCartResponse(cart);
    }

    @Override
    public CartResponse applyShopVoucher(
            Long userId,
            Long shopId,
            CartShopVoucherRequest request) {
        Cart cart = getOrCreateCart(userId);
        ensureCartContainsShop(userId, shopId);
        ShopVoucher voucher = voucherService.getApplicableShopVoucher(shopId, request.getShopVoucherId());
        CartShopVoucher selection = cartShopVoucherRepository
                .findByCartIdAndShopVoucherShopId(cart.getId(), shopId)
                .orElseGet(CartShopVoucher::new);
        selection.setCart(cart);
        selection.setShopVoucher(voucher);
        cartShopVoucherRepository.save(selection);
        return buildCartResponse(cart);
    }

    @Override
    public CartResponse removeShopVoucher(Long userId, Long shopId) {
        Cart cart = getOrCreateCart(userId);
        cartShopVoucherRepository.findByCartIdAndShopVoucherShopId(cart.getId(), shopId)
                .ifPresent(cartShopVoucherRepository::delete);
        return buildCartResponse(cart);
    }

    private Cart getOrCreateCart(Long userId) {
        return cartRepository.findByUserId(userId).orElseGet(() -> {
            User user = userAccountService.getRequiredUser(userId);
            Cart cart = new Cart();
            cart.setUser(user);
            return cartRepository.save(cart);
        });
    }

    private CartItem getCartItem(Long userId, Long itemId) {
        return cartItemRepository.findByCartUserIdAndId(userId, itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));
    }

    private CartItem createCartItem(Cart cart, ProductVariant variant) {
        CartItem item = new CartItem();
        item.setCart(cart);
        item.setProductVariant(variant);
        item.setAddedAt(LocalDateTime.now());
        return item;
    }

    private CartResponse buildCartResponse(Cart cart) {
        List<CartItemResponse> itemResponses = cartItemConverter.toResponseList(
                cartItemRepository.findByCartUserId(cart.getUser().getId())
        );
        Map<Long, CartShopVoucher> vouchersByShopId = cartShopVoucherRepository
                .findByCartId(cart.getId())
                .stream()
                .collect(Collectors.toMap(
                        selection -> selection.getShopVoucher().getShop().getId(),
                        Function.identity(),
                        (first, second) -> first
                ));
        Map<Long, List<CartItemResponse>> itemsByShopId = new LinkedHashMap<>();
        for (CartItemResponse item : itemResponses) {
            itemsByShopId.computeIfAbsent(item.getShopId(), key -> new ArrayList<>()).add(item);
        }

        List<CartShopResponse> shops = new ArrayList<>();
        BigDecimal merchandiseTotal = ZERO;
        BigDecimal shopDiscountTotal = ZERO;
        int selectedCount = 0;
        int totalQuantity = 0;
        for (Map.Entry<Long, List<CartItemResponse>> entry : itemsByShopId.entrySet()) {
            List<CartItemResponse> shopItems = entry.getValue();
            CartItemResponse firstItem = shopItems.get(0);
            CartShopResponse shop = new CartShopResponse();
            shop.setShopId(entry.getKey());
            shop.setShopName(firstItem.getShopName());
            shop.setShopStatus(firstItem.getShopStatus());
            shop.setItems(shopItems);

            BigDecimal subtotal = shopItems.stream()
                    .filter(this::isSelectedAndPurchasable)
                    .map(CartItemResponse::getTotalPrice)
                    .filter(value -> value != null)
                    .reduce(ZERO, BigDecimal::add);
            CartShopVoucher selection = vouchersByShopId.get(entry.getKey());
            BigDecimal discount = ZERO;
            if (selection != null) {
                shop.setShopVoucherId(selection.getShopVoucher().getId());
                discount = voucherService.calculateDiscount(selection.getShopVoucher(), subtotal);
            }
            shop.setSubtotal(subtotal);
            shop.setDiscountTotal(discount);
            shop.setTotalPrice(subtotal.subtract(discount).max(ZERO));
            shops.add(shop);

            merchandiseTotal = merchandiseTotal.add(subtotal);
            shopDiscountTotal = shopDiscountTotal.add(discount);
            selectedCount += (int) shopItems.stream().filter(this::isSelectedAndPurchasable).count();
            totalQuantity += shopItems.stream()
                    .filter(this::isSelectedAndPurchasable)
                    .map(CartItemResponse::getQuantity)
                    .filter(quantity -> quantity != null)
                    .mapToInt(Integer::intValue)
                    .sum();
        }

        BigDecimal afterShopDiscount = merchandiseTotal.subtract(shopDiscountTotal).max(ZERO);
        BigDecimal platformDiscount = cart.getPlatformVoucher() == null
                ? ZERO
                : voucherService.calculateDiscount(cart.getPlatformVoucher(), afterShopDiscount);
        BigDecimal discountTotal = shopDiscountTotal.add(platformDiscount);

        CartResponse response = cartConverter.toResponse(cart);
        response.setShops(shops);
        response.setSelectedCount(selectedCount);
        response.setTotalQuantity(totalQuantity);
        response.setMerchandiseTotal(merchandiseTotal);
        response.setShopDiscountTotal(shopDiscountTotal);
        response.setPlatformDiscountTotal(platformDiscount);
        response.setDiscountTotal(discountTotal);
        response.setTotalPrice(merchandiseTotal.subtract(discountTotal).max(ZERO));
        return response;
    }

    private void validatePlatformVoucherMinimumSpend(Cart cart, PlatformVoucher voucher) {
        CartResponse response = buildCartResponse(cart);
        BigDecimal eligibleTotal = response.getMerchandiseTotal()
                .subtract(response.getShopDiscountTotal())
                .max(ZERO);
        voucherService.validatePlatformVoucherMinimumSpend(voucher, eligibleTotal);
    }

    private boolean isPurchasable(CartItem item) {
        return productVariantService.isPurchasable(item.getProductVariant(), item.getQuantity());
    }

    private boolean isSelectedAndPurchasable(CartItemResponse item) {
        return Boolean.TRUE.equals(item.getIsSelected())
                && Boolean.TRUE.equals(item.getIsPurchasable());
    }

    private void ensureCartContainsShop(Long userId, Long shopId) {
        boolean containsShop = cartItemRepository
                .findByCartUserIdAndProductVariantProductShopId(userId, shopId)
                .stream()
                .anyMatch(this::isPurchasable);
        if (!containsShop) {
            throw new ResourceNotFoundException("Cart does not contain purchasable items from this shop");
        }
    }

    private void removeUnusedShopVouchers(Cart cart) {
        List<Long> shopIds = cartItemRepository.findByCartUserId(cart.getUser().getId())
                .stream()
                .map(CartItem::getProductVariant)
                .filter(variant -> variant != null && variant.getProduct() != null)
                .map(variant -> variant.getProduct().getShop())
                .filter(shop -> shop != null)
                .map(Shop::getId)
                .distinct()
                .toList();
        cartShopVoucherRepository.findByCartId(cart.getId()).stream()
                .filter(selection -> !shopIds.contains(
                        selection.getShopVoucher().getShop().getId()
                ))
                .forEach(cartShopVoucherRepository::delete);
    }

    @Override
    public void createCartForUser(User user) {
        Cart cart = new Cart();
        cart.setUser(user);
        cartRepository.save(cart);
    }

    @Override
    public CartResponse checkout(Long userId) {
        // create numerous orders, order items, ...
        // create pending payment for each order
        // call payment online gateway to process all payments in one transaction
        // if failed, still pending but set expiration time to 5 minutes later.
        // if successful, set payment status to SUCCESS and minus stock quantity of each product variant, minus voucher quantity, and set order status to PAID 
        return null;
    }

}
