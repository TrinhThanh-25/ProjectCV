
package com.example.demo.shop.service;

import org.springframework.stereotype.Service;

import com.example.demo.shop.converter.ShopConverter;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.engagement.repository.ReviewRepository;
import com.example.demo.engagement.repository.UserShopFollowRepository;
import com.example.demo.order.converter.OrderConverter;
import com.example.demo.shop.dto.request.ShopRequest;
import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.entity.Order;
import com.example.demo.order.repository.OrderRepository;
import java.util.List;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.repository.ShopRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.UserRepository;
import java.time.LocalDateTime;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShopServiceImpl implements ShopService {
    private final ShopRepository shopRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final ReviewRepository reviewRepository;
    private final UserShopFollowRepository userShopFollowRepository;
    private final ShopConverter shopConverter;
    private final OrderConverter orderConverter;

    public ShopServiceImpl(
            ShopRepository shopRepository,
            OrderRepository orderRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            ReviewRepository reviewRepository,
            UserShopFollowRepository userShopFollowRepository,
            ShopConverter shopConverter,
            OrderConverter orderConverter) {
        this.shopRepository = shopRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.reviewRepository = reviewRepository;
        this.userShopFollowRepository = userShopFollowRepository;
        this.shopConverter = shopConverter;
        this.orderConverter = orderConverter;
    }

    @Override
    public ShopResponse getShopById(Long userId, Long shopId) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found"));
        return toResponse(shop, userId);
    }

    @Override
    @Transactional
    public ShopResponse createShop(Long userId, ShopRequest shopRequest) {
        User user = getUser(userId);
        if (shopRepository.findByOwnerId(userId).isPresent()) {
            throw new IllegalStateException("User already has a shop");
        }
        Shop shop = shopConverter.toEntity(shopRequest);
        shop.setOwner(user);
        shop.setJoinDate(LocalDateTime.now());
        shop = shopRepository.save(shop);
        return toResponse(shop, userId);
    }

    @Override
    public ShopResponse getShopByOwnerId(Long userId) {
        getUser(userId);
        Shop shop = shopRepository.findByOwnerId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found"));
        return toResponse(shop, userId);
    }

    @Override
    @Transactional
    public ShopResponse updateShop(Long userId, ShopRequest shopRequest) {
        getUser(userId);
        Shop shop = shopRepository.findByOwnerId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found"));
        shopConverter.updateEntity(shopRequest, shop);
        shop = shopRepository.save(shop);
        return toResponse(shop, userId);
    }

    @Override
    @Transactional
    public void deleteShop(Long userId) {
        getUser(userId);
        Shop shop = shopRepository.findByOwnerId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found"));
        shopRepository.delete(shop);
    }

    @Override
    public List<OrderResponse> getShopOrders(Long userId) {
        getUser(userId);
        getShop(userId);
        return orderConverter.toResponseList(orderRepository.findByShopOwnerId(userId));
    }

    @Override
    public OrderResponse getShopOrderById(Long userId, Long orderId) {
        getUser(userId);
        getShop(userId);
        Order order = orderRepository.findByShopOwnerIdAndId(userId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        return orderConverter.toResponse(order);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Shop getShop(Long userId) {
        return shopRepository.findByOwnerId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found"));
    }

    private ShopResponse toResponse(Shop shop, Long userId) {
        Long shopId = shop.getId();
        long followerCount = userShopFollowRepository.countByShopId(shopId);
        boolean following = userId != null
                && userShopFollowRepository.existsByUserIdAndShopId(userId, shopId);
        Double rating = reviewRepository.findAverageRatingByShopId(shopId);
        long ratingCount = reviewRepository.countByOrderItemProductVariantProductShopId(shopId);
        long productCount = productRepository.countByShopId(shopId);
        return shopConverter.toResponse(
                shop,
                followerCount,
                following,
                rating == null ? 0.0 : rating,
                ratingCount,
                productCount
        );
    }
}
