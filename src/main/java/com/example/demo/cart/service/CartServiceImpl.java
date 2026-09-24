package com.example.demo.cart.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.demo.cart.converter.CartConverter;
import com.example.demo.cart.converter.CartItemConverter;
import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.response.CartItemResponse;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.repository.CartItemRepository;
import com.example.demo.cart.repository.CartRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.UserRepository;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartServiceImpl implements CartService {
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;
    private final CartConverter cartConverter;
    private final CartItemConverter cartItemConverter;

    public CartServiceImpl(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            UserRepository userRepository,
            CartConverter cartConverter,
            CartItemConverter cartItemConverter) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.userRepository = userRepository;
        this.cartConverter = cartConverter;
        this.cartItemConverter = cartItemConverter;
    }

    @Override
    public CartResponse getCart(Long userId) {
        getUser(userId);
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found"));
        return cartConverter.toResponse(cart);
    }

    @Override
    public List<CartItemResponse> getCartItems(Long userId) {
        getUser(userId);
        List<CartItem> cartItems = cartItemRepository.findByCartUserId(userId);
        return cartItemConverter.toResponseList(cartItems);
    }

    @Override
    @Transactional
    public CartItemResponse addCartItem(Long userId, CartItemRequest cartItemRequest) {
        getUser(userId);
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found"));
        CartItem cartItem = cartItemConverter.toEntity(cartItemRequest);
        cartItem.setCart(cart);
        cartItem = cartItemRepository.save(cartItem);
        return cartItemConverter.toResponse(cartItem);
    }

    @Override
    @Transactional
    public CartItemResponse updateCartItem(
            Long userId,
            Long itemId,
            CartItemRequest cartItemRequest) {
        getUser(userId);
        CartItem cartItem = cartItemRepository.findByCartUserIdAndId(userId, itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));
        cartItemConverter.updateEntity(cartItemRequest, cartItem);
        cartItem = cartItemRepository.save(cartItem);
        return cartItemConverter.toResponse(cartItem);
    }

    @Override
    @Transactional
    public void deleteCartItem(Long userId, Long itemId) {
        getUser(userId);
        CartItem cartItem = cartItemRepository.findByCartUserIdAndId(userId, itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));
        cartItemRepository.delete(cartItem);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
