package com.example.demo.engagement.service;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.common.converter.PageConverter;
import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.common.response.PageResponse;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.engagement.repository.WishlistRepository;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WishlistServiceImpl implements WishlistService {

    private final WishlistRepository wishlistRepository;
    private final UserService userService;
    private final ProductService productService;

    public WishlistServiceImpl(
        WishlistRepository wishlistRepository,
        UserService userService,
        ProductService productService
    ) {
        this.wishlistRepository = wishlistRepository;
        this.userService = userService;
        this.productService = productService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductCardResponse> getWishlist(Long userId, Pageable pageable) {
        userService.getUserEntity(userId);
        Page<Wishlist> wishlist = wishlistRepository.findByUserId(userId, pageable);
        List<Product> products = wishlist.getContent().stream()
            .map(Wishlist::getProduct)
            .toList();
        return PageConverter.toResponse(wishlist, productService.getProductCards(products));
    }

    @Override
    @Transactional
    public ProductCardResponse addProduct(Long userId, Long productId) {
        User user = userService.getUserEntity(userId);
        Product product = productService.getProductEntity(productId);
        validateNotInWishlist(userId, productId);
        Wishlist wishlist = new Wishlist();
        wishlist.setUser(user);
        wishlist.setProduct(product);
        wishlist.setAddedAt(Instant.now());
        wishlist = wishlistRepository.save(wishlist);
        return productService.getProductCard(wishlist.getProduct());
    }

    @Override
    @Transactional
    public void removeProduct(Long userId, Long productId) {
        Wishlist wishlist = getWishlistEntity(userId, productId);
        wishlistRepository.delete(wishlist);
    }

    private void validateNotInWishlist(Long userId, Long productId) {
        if (wishlistRepository.findByUserIdAndProductId(userId, productId).isPresent()) {
            throw new BusinessConflictException("Product already exists in wishlist");
        }
    }

    private Wishlist getWishlistEntity(Long userId, Long productId) {
        return wishlistRepository
            .findByUserIdAndProductId(userId, productId)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found in wishlist"));
    }
}
