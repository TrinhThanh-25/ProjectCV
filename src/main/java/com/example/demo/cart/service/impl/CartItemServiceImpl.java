package com.example.demo.cart.service.impl;

import com.example.demo.cart.converter.CartItemConverter;
import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.repository.CartItemRepository;
import com.example.demo.cart.service.CartItemService;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.service.ProductVariantService;
import com.example.demo.common.exception.ResourceNotFoundException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CartItemServiceImpl implements CartItemService {

    private static final int VARIANT_CHANGE_QUANTITY = 1;

    private final CartItemRepository repository;
    private final ProductVariantService productVariantService;
    private final CartItemConverter cartItemConverter;

    @Override
    @Transactional
    public void addCartItem(Cart cart, ProductVariant variant, CartItemRequest request) {
        productVariantService.validateQuantity(variant, request.getQuantity());
        CartItem existing = repository
            .findByCartUserIdAndProductVariantId(cart.getUser().getId(), variant.getId())
            .orElse(null);

        CartItem item = existing;
        if (item == null) {
            item = cartItemConverter.toEntity(request);
            item.setCart(cart);
            item.setProductVariant(variant);
            item.setAddedAt(Instant.now());
        }
        item.setQuantity(request.getQuantity());
        repository.save(item);
        if (cart.getCartItems() == null) {
            cart.setCartItems(new ArrayList<>());
        }
        if (!cart.getCartItems().contains(item)) {
            cart.getCartItems().add(item);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public CartItem getCartItemEntity(Long userId, Long itemId) {
        return repository
            .findByCartUserIdAndId(userId, itemId)
            .orElseThrow(() ->
                new ResourceNotFoundException("Cart item not found with ID: " + itemId)
            );
    }

    @Override
    @Transactional
    public void deleteCartItem(CartItem cartItem) {
        repository.delete(cartItem);
        if (cartItem.getCart().getCartItems() != null) {
            cartItem.getCart().getCartItems().remove(cartItem);
        }
    }

    @Override
    @Transactional
    public void updateQuantity(CartItem item, Integer quantity) {
        ProductVariant variant = productVariantService.getProductVariantEntity(item.getProductVariant().getId());
        productVariantService.validateQuantity(variant, quantity);
        item.setQuantity(quantity);
    }

    @Override
    @Transactional
    public CartItem changeVariant(CartItem item, Long targetProductVariantId) {
        ProductVariant target = productVariantService.getProductVariantEntity(targetProductVariantId);
        if (item.getProductVariant().getId().equals(targetProductVariantId)) {
            // A fresh same-target command is a validated no-op, not a quantity reset.
            productVariantService.validateQuantity(target, item.getQuantity());
            return item;
        }
        productVariantService.validateQuantity(target, VARIANT_CHANGE_QUANTITY);
        CartItem existing = repository.findByCartUserIdAndProductVariantId(
            item.getCart().getUser().getId(), targetProductVariantId).orElse(null);
        if (existing != null) {
            existing.setQuantity(VARIANT_CHANGE_QUANTITY);
            repository.save(existing);
            deleteCartItem(item);
            return existing;
        }
        item.setProductVariant(target);
        item.setQuantity(VARIANT_CHANGE_QUANTITY);
        return item;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CartItem> getSelectedCartItemEntitiesForShop(Long userId, Long shopId) {
        return repository.findByCartUserIdAndProductVariantProductShopIdAndIsSelectedTrue(
            userId,
            shopId
        );
    }
}
