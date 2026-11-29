package com.example.demo.shop.service;

import static com.example.demo.testdata.common.StatisticsTestData.ratingStatistics;
import static com.example.demo.testdata.shop.ShopTestData.shop;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.example.demo.catalog.service.ProductStatisticsService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.service.ReviewStatisticsService;
import com.example.demo.engagement.service.UserShopFollowStatisticsService;
import com.example.demo.shop.converter.ShopConverter;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.repository.ShopRepository;
import com.example.demo.shop.service.impl.ShopServiceImpl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ShopServiceImplTest {

    @Mock
    ShopRepository shopRepository;

    @Mock
    ReviewStatisticsService reviewStatisticsService;

    @Mock
    UserShopFollowStatisticsService userShopFollowStatisticsService;

    @Mock
    ProductStatisticsService productStatisticsService;

    private ShopServiceImpl service;

    @BeforeEach
    void setup() {
        service = new ShopServiceImpl(
            shopRepository,
            reviewStatisticsService,
            userShopFollowStatisticsService,
            productStatisticsService,
            new ShopConverter()
        );
    }

    @Test
    void getShop_shouldIncludeShopStatistics() {
        Shop shop = shop();
        when(shopRepository.findByIdAndShopStatus(2L, ShopStatus.ACTIVE)).thenReturn(
            Optional.of(shop)
        );
        when(userShopFollowStatisticsService.getShopFollowerCount(2L)).thenReturn(8L);
        when(userShopFollowStatisticsService.isFollowing(1L, 2L)).thenReturn(true);
        when(reviewStatisticsService.getShopStatistics(List.of(2L)))
            .thenReturn(Map.of(2L, ratingStatistics(2L, 4.5, 3L)));
        when(productStatisticsService.getProductCountForShop(2L)).thenReturn(7L);
        ShopResponse response = service.getShop(1L, 2L);

        assertThat(response.getFollowerCount()).isEqualTo(8L);
        assertThat(response.getFollowing()).isTrue();
        assertThat(response.getRating()).isEqualTo(4.5);
        assertThat(response.getRatingCount()).isEqualTo(3L);
        assertThat(response.getProductCount()).isEqualTo(7L);
    }

    @Test
    void getShop_shouldDefaultReviewStatistics_whenShopHasNoReviews() {
        when(shopRepository.findByIdAndShopStatus(2L, ShopStatus.ACTIVE))
            .thenReturn(Optional.of(shop()));

        ShopResponse response = service.getShop(1L, 2L);

        assertThat(response.getRating()).isZero();
        assertThat(response.getRatingCount()).isZero();
    }

    @Test
    void getShopEntity_shouldThrowNotFound_whenEntityIsMissing() {
        assertThrows(ResourceNotFoundException.class, () -> service.getShopEntity(2L));
    }

    @Test
    void getShopEntity_shouldReturnExistingEntity() {
        Shop shop = shop();
        when(shopRepository.findByIdAndShopStatus(2L, ShopStatus.ACTIVE)).thenReturn(
            Optional.of(shop)
        );

        assertThat(service.getShopEntity(2L)).isSameAs(shop);
    }

    @Test
    void getOwnedShopEntity_shouldReturnEmpty_whenUserHasNoShop() {
        assertThat(service.getOwnedShopEntity(1L).isEmpty()).isTrue();
    }

    @Test
    void getOwnedShopEntity_shouldReturnOwnedShop() {
        Shop shop = shop();
        when(shopRepository.findByOwnerId(1L)).thenReturn(Optional.of(shop));

        assertThat(service.getOwnedShopEntity(1L).orElseThrow()).isSameAs(shop);
    }

    @Test
    void getShopSummary_shouldIncludeFollowerCount() {
        Shop shop = shop();
        when(userShopFollowStatisticsService.getShopFollowerCounts(List.of(2L))).thenReturn(Map.of(2L, 8L));
        when(reviewStatisticsService.getShopStatistics(List.of(2L))).thenReturn(Map.of(2L, ratingStatistics(2L, 4.5, 3L)));
        when(productStatisticsService.getProductCountsForShops(List.of(2L))).thenReturn(Map.of(2L, 7L));

        assertThat(service.getShopSummary(shop).getFollowerCount()).isEqualTo(8L);
    }

    @Test
    void getShopSummaries_shouldReturnEmptyList_whenNoShopsExist() {
        assertThat(service.getShopSummaries(List.of()).isEmpty()).isTrue();
    }
}
