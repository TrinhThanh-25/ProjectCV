package com.example.demo.shop.converter;

import static com.example.demo.testdata.common.TimeTestData.EVENT_TIME;
import static com.example.demo.testdata.shop.ShopTestData.activeShop;
import static com.example.demo.testdata.shop.ShopTestData.shop;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.shop.converter.ShopConverter.SummaryStatistics;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ShopConverterTest {

    private final ShopConverter converter = new ShopConverter();

    @Test
    void toResponse_shouldMapAllShopFieldsAndSuppliedStatistics() {
        Shop shop = activeShop();
        shop.setDescription("Description");
        shop.setAddress("HCM");
        shop.setProfileImageUrl("avatar");
        LocalDateTime joined = EVENT_TIME;
        LocalDateTime before = LocalDateTime.now();

        ShopResponse result = converter.toResponse(shop, 8L, true, 4.5, 3L, 7L);

        LocalDateTime after = LocalDateTime.now();

        assertThat(result)
            .usingRecursiveComparison()
            .ignoringFields("joinedDays")
            .isEqualTo(
                ShopResponse.builder()
                    .id(2L)
                    .shopName("Demo shop")
                    .description("Description")
                    .shopStatus(ShopStatus.ACTIVE)
                    .address("HCM")
                    .profileImageUrl("avatar")
                    .joinDate(joined)
                    .ownerId(1L)
                    .followerCount(8L)
                    .following(true)
                    .rating(4.5)
                    .ratingCount(3L)
                    .productCount(7L)
                    .build()
            );
        assertThat(result.getJoinedDays()).isBetween(
            ChronoUnit.DAYS.between(joined, before),
            ChronoUnit.DAYS.between(joined, after)
        );
    }

    @Test
    void toResponse_shouldPreserveNullOwnerDateAndStatistics_whenNotProvided() {
        Shop shop = shop();
        shop.setOwner(null);

        ShopResponse result = converter.toResponse(shop, null, null, null, null, null);

        assertThat(result.getJoinedDays()).isNull();
        assertThat(result.getJoinDate()).isNull();
        assertThat(result.getOwnerId()).isNull();
        assertThat(result.getFollowerCount()).isNull();
        assertThat(result.getFollowing()).isNull();
        assertThat(result.getRating()).isNull();
        assertThat(result.getRatingCount()).isNull();
        assertThat(result.getProductCount()).isNull();
    }

    @Test
    void toSummaryResponse_shouldMapAllSummaryFieldsAndSuppliedStatistics() {
        Shop shop = shop();
        shop.setProfileImageUrl("avatar");

        ShopSummaryResponse result = converter.toSummaryResponse(shop, 8L, 4.5, 3L, 7L);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                ShopSummaryResponse.builder()
                    .id(2L)
                    .shopName("Demo shop")
                    .profileImageUrl("avatar")
                    .shopStatus(ShopStatus.ACTIVE)
                    .followerCount(8L)
                    .rating(4.5)
                    .ratingCount(3L)
                    .productCount(7L)
                    .joinedDays(null)
                    .build()
            );
    }

    @ParameterizedTest(name = "joined {0} hours ago -> {1} full days")
    @CsvSource({ "12,0", "36,1", "228,9", "-240,0" })
    void toSummaryResponse_shouldCountCompletedDaysAndClampFutureDate(
        long hoursAgo,
        long expected
    ) {
        Shop shop = shop();
        shop.setJoinDate(LocalDateTime.now().minusHours(hoursAgo));

        ShopSummaryResponse result = converter.toSummaryResponse(shop, 0L, 0.0, 0L, 0L);

        assertThat(result.getJoinedDays()).isEqualTo(expected);
    }

    @Test
    void toSummaryResponseList_shouldMapEachShopWithItsOwnStatisticsInInputOrder() {
        Shop first = shop();
        first.setId(9L);
        first.setShopName("First");
        Shop second = shop();
        second.setId(2L);
        second.setShopName("Second");
        Map<Long, SummaryStatistics> statistics = Map.of(
            9L,
            new ShopConverter.SummaryStatistics(8L, 4.5, 3L, 7L),
            2L,
            new ShopConverter.SummaryStatistics(0L, null, 0L, 0L)
        );

        List<ShopSummaryResponse> result = converter.toSummaryResponseList(
            List.of(first, second),
            s -> statistics.get(s.getId())
        );

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(
                    ShopSummaryResponse.builder()
                        .id(9L)
                        .shopName("First")
                        .shopStatus(ShopStatus.ACTIVE)
                        .followerCount(8L)
                        .rating(4.5)
                        .ratingCount(3L)
                        .productCount(7L)
                        .build(),
                    ShopSummaryResponse.builder()
                        .id(2L)
                        .shopName("Second")
                        .shopStatus(ShopStatus.ACTIVE)
                        .followerCount(0L)
                        .ratingCount(0L)
                        .productCount(0L)
                        .build()
                )
            );
    }

    @Test
    void toSummaryResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(
            converter.toSummaryResponseList(List.of(), s -> {
                throw new AssertionError("Empty input must not request statistics");
            })
        ).isEmpty();
    }
}
