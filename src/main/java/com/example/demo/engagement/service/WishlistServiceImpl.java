package com.example.demo.engagement.service;

import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.converter.WishlistConverter;
import com.example.demo.engagement.dto.response.WishlistResponse;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.engagement.repository.WishlistRepository;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WishlistServiceImpl implements WishlistService {
    private final WishlistRepository wishlistRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final WishlistConverter wishlistConverter;

    public WishlistServiceImpl(
            WishlistRepository wishlistRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            WishlistConverter wishlistConverter) {
        this.wishlistRepository = wishlistRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.wishlistConverter = wishlistConverter;
    }

    @Override
    public List<WishlistResponse> getWishlist(Long userId) {
        getUser(userId);
        List<Wishlist> wishlists = wishlistRepository.findByUserIdOrderByAddedAtDesc(userId);
        return wishlistConverter.toResponseList(wishlists);
    }

    @Override
    @Transactional
    public WishlistResponse addProduct(Long userId, Long productId) {
        User user = getUser(userId);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        if (wishlistRepository.findByUserIdAndProductId(userId, productId).isPresent()) {
            throw new IllegalStateException("Product already exists in wishlist");
        }
        Wishlist wishlist = new Wishlist();
        wishlist.setUser(user);
        wishlist.setProduct(product);
        wishlist.setAddedAt(LocalDateTime.now());
        wishlist = wishlistRepository.save(wishlist);
        return wishlistConverter.toResponse(wishlist);
    }

    @Override
    @Transactional
    public void removeProduct(Long userId, Long productId) {
        getUser(userId);
        Wishlist wishlist = wishlistRepository.findByUserIdAndProductId(userId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found in wishlist"));
        wishlistRepository.delete(wishlist);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
