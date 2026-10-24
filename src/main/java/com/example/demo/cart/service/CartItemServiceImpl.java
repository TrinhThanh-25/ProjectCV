package com.example.demo.cart.service;

import com.example.demo.cart.converter.CartItemConverter;
import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.repository.CartItemRepository;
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
        long quantity =
            (long) request.getQuantity() +
            (existing == null || existing.getQuantity() == null ? 0 : existing.getQuantity());
        productVariantService.validateQuantity(variant, quantity);

        CartItem item = existing;
        if (item == null) {
            item = cartItemConverter.toEntity(request);
            item.setCart(cart);
            item.setProductVariant(variant);
            item.setAddedAt(Instant.now());
        }
        item.setQuantity((int) quantity);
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
    public void updateCartItem(CartItem cartItem, CartItemRequest request) {
        Long targetVariantId = request.getProductVariantId() == null
            ? cartItem.getProductVariant().getId()
            : request.getProductVariantId();
        ProductVariant targetVariant = productVariantService.getProductVariantEntity(targetVariantId);

        if (cartItem.getProductVariant().getId().equals(targetVariantId)) {
            productVariantService.validateQuantity(targetVariant, request.getQuantity());
            cartItem.setQuantity(request.getQuantity());
            return;
        }

        CartItem existingItem = repository
            .findByCartUserIdAndProductVariantId(
                cartItem.getCart().getUser().getId(),
                targetVariantId
            )
            .orElse(null);
        if (existingItem != null) {
            long mergedQuantity = (long) existingItem.getQuantity() + request.getQuantity();
            productVariantService.validateQuantity(targetVariant, mergedQuantity);
            existingItem.setQuantity((int) mergedQuantity);
            repository.save(existingItem);
            deleteCartItem(cartItem);
            return;
        }

        productVariantService.validateQuantity(targetVariant, request.getQuantity());
        cartItem.setProductVariant(targetVariant);
        cartItem.setQuantity(request.getQuantity());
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
