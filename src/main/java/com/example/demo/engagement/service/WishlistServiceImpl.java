package com.example.demo.engagement.service;

import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.service.ProductAccessService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.catalog.converter.ProductConverter;
import com.example.demo.catalog.dto.response.ProductResponse;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.engagement.repository.WishlistRepository;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserAccountService;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.engagement.repository.ReviewRepository;
import com.example.demo.order.service.OrderService;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class WishlistServiceImpl implements WishlistService {
    private final WishlistRepository wishlistRepository;
    private final UserAccountService userAccountService;
    private final ProductAccessService productAccessService;
    private final ProductConverter productConverter;
    private final ReviewRepository reviewRepository;
    private final OrderService orderService;

    public WishlistServiceImpl(
            WishlistRepository wishlistRepository,
            UserAccountService userAccountService,
            ProductAccessService productAccessService,
            ProductConverter productConverter,
            ReviewRepository reviewRepository,
            OrderService orderService) {
        this.wishlistRepository = wishlistRepository;
        this.userAccountService = userAccountService;
        this.productAccessService = productAccessService;
        this.productConverter = productConverter;
        this.reviewRepository = reviewRepository;
        this.orderService = orderService;
    }

    @Override
    public List<ProductResponse> getWishlist(Long userId) {
        return wishlistRepository.findByUserIdOrderByAddedAtDesc(userId).stream()
                .map(Wishlist::getProduct)
                .map(this::toProductResponse)
                .toList();
    }

    @Override
    public ProductResponse addProduct(Long userId, Long productId) {
        User user = userAccountService.getRequiredUser(userId);
        Product product = productAccessService.getRequiredPublicProduct(productId);
        if (wishlistRepository.findByUserIdAndProductId(userId, productId).isPresent()) {
            throw new IllegalStateException("Product already exists in wishlist");
        }
        Wishlist wishlist = new Wishlist();
        wishlist.setUser(user);
        wishlist.setProduct(product);
        wishlist.setAddedAt(LocalDateTime.now());
        wishlist = wishlistRepository.save(wishlist);
        return toProductResponse(wishlist.getProduct());
    }

    @Override
    public void removeProduct(Long userId, Long productId) {
        Wishlist wishlist = wishlistRepository.findByUserIdAndProductId(userId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found in wishlist"));
        wishlistRepository.delete(wishlist);
    }

    private ProductResponse toProductResponse(Product product) {
        ProductResponse response = productConverter.toResponse(product);
        List<BigDecimal> prices = product.getVariants().stream()
                .map(ProductVariant::getSellingPrice)
                .filter(price -> price != null)
                .toList();
        response.setMinPrice(prices.stream().min(BigDecimal::compareTo).orElse(BigDecimal.ZERO));
        response.setMaxPrice(prices.stream().max(BigDecimal::compareTo).orElse(BigDecimal.ZERO));
        Double rating = reviewRepository.findAverageRatingByProductId(product.getId());
        response.setRating(rating == null ? 0.0 : rating);
        response.setSoldCount(orderService.getSoldQuantityForProduct(product.getId()));
        return response;
    }

}
