package com.example.demo;

import com.example.demo.catalog.converter.ProductConverter;
import com.example.demo.catalog.service.ProductAccessService;
import com.example.demo.engagement.service.EngagementStatisticsService;
import com.example.demo.shop.service.ShopServiceImpl;
import com.example.demo.user.service.UserAccountService;
import com.example.demo.user.repository.RoleRepository;
import com.example.demo.order.repository.OrderRepository;
import com.example.demo.order.service.OrderServiceImpl;
import com.example.demo.order.converter.OrderConverter;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.converter.UserShopFollowConverter;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.engagement.repository.ReviewRepository;
import com.example.demo.engagement.repository.UserShopFollowRepository;
import com.example.demo.engagement.repository.WishlistRepository;
import com.example.demo.engagement.service.UserShopFollowServiceImpl;
import com.example.demo.engagement.service.WishlistServiceImpl;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.order.repository.OrderItemRepository;
import com.example.demo.shop.converter.ShopConverter;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.repository.ShopRepository;
import com.example.demo.payment.service.PaymentService;
import com.example.demo.shipping.service.ShippingService;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EngagementServiceTests {
    private final UserRepository users = mock(UserRepository.class);
    private final ShopRepository shops = mock(ShopRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final ReviewRepository reviews = mock(ReviewRepository.class);
    private final OrderItemRepository orderItems = mock(OrderItemRepository.class);
    private final UserShopFollowRepository follows = mock(UserShopFollowRepository.class);
    private final WishlistRepository wishlists = mock(WishlistRepository.class);
    private final UserShopFollowServiceImpl followService = new UserShopFollowServiceImpl(
            follows,
            new UserAccountService(users, mock(RoleRepository.class), mock(PasswordEncoder.class)),
            new ShopServiceImpl(
                    shops, new ProductAccessService(products),
                    new EngagementStatisticsService(reviews, follows), new ShopConverter()
            ),
            new UserShopFollowConverter()
    );
    private final WishlistServiceImpl wishlistService = new WishlistServiceImpl(
            wishlists,
            new UserAccountService(users, mock(RoleRepository.class), mock(PasswordEncoder.class)),
            new ProductAccessService(products), new ProductConverter(), reviews,
            new OrderServiceImpl(
                    mock(OrderRepository.class),
                    orderItems,
                    new OrderConverter(),
                    mock(ShippingService.class),
                    mock(PaymentService.class)
            )
    );

    @Test
    void cannotFollowUnavailableShop() {
        when(users.findById(1L)).thenReturn(Optional.of(new User()));
        when(shops.findByIdAndShopStatus(2L, ShopStatus.ACTIVE)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> followService.followShop(1L, 2L));
        verify(follows, never()).save(any());
    }

    @Test
    void activeShopFollowRecordsCurrentUserAndTimestamp() {
        User user = new User();
        user.setId(1L);
        Shop shop = new Shop();
        shop.setId(2L);
        shop.setShopStatus(ShopStatus.ACTIVE);
        when(users.findById(1L)).thenReturn(Optional.of(user));
        when(shops.findByIdAndShopStatus(2L, ShopStatus.ACTIVE)).thenReturn(Optional.of(shop));
        when(follows.save(any())).thenAnswer(call -> call.getArgument(0));
        var response = followService.followShop(1L, 2L);
        assertEquals(1L, response.getUserId());
        assertEquals(2L, response.getShopId());
        assertNotNull(response.getFollowedAt());
        assertEquals(2L, response.getShop().getId());
    }

    @Test
    void duplicateFollowIsRejected() {
        when(users.findById(1L)).thenReturn(Optional.of(new User()));
        when(shops.findByIdAndShopStatus(2L, ShopStatus.ACTIVE)).thenReturn(Optional.of(new Shop()));
        when(follows.existsByUserIdAndShopId(1L, 2L)).thenReturn(true);
        assertThrows(IllegalStateException.class, () -> followService.followShop(1L, 2L));
        verify(follows, never()).save(any());
    }

    @Test
    void unfollowUsesCurrentUserWithoutRequiringActiveShop() {
        UserShopFollow follow = new UserShopFollow();
        when(follows.findByUserIdAndShopId(1L, 2L)).thenReturn(Optional.of(follow));
        followService.unfollowShop(1L, 2L);
        verify(follows).delete(follow);
        verifyNoInteractions(shops);
        assertThrows(ResourceNotFoundException.class, () -> followService.unfollowShop(3L, 2L));
    }

    @Test
    void followedShopsIncludeSummaryStatistics() {
        Shop shop = new Shop();
        shop.setId(2L);
        when(follows.findFollowedShopsByUserId(1L, ShopStatus.ACTIVE)).thenReturn(List.of(shop));
        when(follows.countByShopId(2L)).thenReturn(12L);
        when(reviews.findAverageRatingByShopId(2L)).thenReturn(4.5);
        var response = followService.getFollowedShops(1L);
        assertEquals(1, response.size());
        assertEquals(12L, response.getFirst().getFollowerCount());
        assertEquals(4.5, response.getFirst().getRating());
    }

    @Test
    void wishlistReturnsProductsWithCardStatistics() {
        Product product = new Product();
        product.setId(7L);
        product.setProductName("Product");
        ProductVariant variant = new ProductVariant();
        variant.setSellingPrice(new BigDecimal("100"));
        product.setVariants(List.of(variant));
        Wishlist item = new Wishlist();
        item.setId(99L);
        item.setProduct(product);
        when(wishlists.findByUserIdOrderByAddedAtDesc(1L)).thenReturn(List.of(item));
        when(reviews.findAverageRatingByProductId(7L)).thenReturn(4.0);
        when(orderItems.sumQuantityByProductIdAndOrderStatus(7L, OrderStatus.COMPLETED)).thenReturn(5L);
        var response = wishlistService.getWishlist(1L).getFirst();
        assertEquals(7L, response.getId());
        assertEquals("Product", response.getProductName());
        assertEquals(new BigDecimal("100"), response.getMinPrice());
        assertEquals(5L, response.getSoldCount());
        assertEquals(4.0, response.getRating());
    }

    @Test
    void cannotAddUnavailableProduct() {
        when(users.findById(1L)).thenReturn(Optional.of(new User()));
        when(products.findByIdAndProductStatusAndShopShopStatus(7L, ProductStatus.ACTIVE, ShopStatus.ACTIVE))
                .thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> wishlistService.addProduct(1L, 7L));
        verify(wishlists, never()).save(any());
    }

    @Test
    void removingWishlistProductIsScopedToCurrentUser() {
        Wishlist item = new Wishlist();
        when(wishlists.findByUserIdAndProductId(1L, 7L)).thenReturn(Optional.of(item));
        wishlistService.removeProduct(1L, 7L);
        verify(wishlists).delete(item);
        assertThrows(ResourceNotFoundException.class, () -> wishlistService.removeProduct(2L, 7L));
    }
}
