package com.example.demo.shop.converter;

import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import com.example.demo.shop.entity.Shop;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Function;
import org.springframework.stereotype.Component;

@Component
public class ShopConverter {

    public ShopResponse toResponse(
        Shop shop,
        Long followerCount,
        Boolean following,
        Double rating,
        Long ratingCount,
        Long productCount
    ) {
        return ShopResponse.builder()
            .id(shop.getId())
            .shopName(shop.getShopName())
            .description(shop.getDescription())
            .shopStatus(shop.getShopStatus())
            .address(shop.getAddress())
            .profileImageUrl(shop.getProfileImageUrl())
            .joinDate(shop.getJoinDate())
            .joinedDays(calculateJoinedDays(shop.getJoinDate()))
            .ownerId(shop.getOwner() == null ? null : shop.getOwner().getId())
            .followerCount(followerCount)
            .following(following)
            .rating(rating)
            .ratingCount(ratingCount)
            .productCount(productCount)
            .build();
    }

    public ShopSummaryResponse toSummaryResponse(
        Shop shop,
        Long followerCount,
        Double rating,
        Long ratingCount,
        Long productCount
    ) {
        return ShopSummaryResponse.builder()
            .id(shop.getId())
            .shopName(shop.getShopName())
            .profileImageUrl(shop.getProfileImageUrl())
            .shopStatus(shop.getShopStatus())
            .followerCount(followerCount)
            .rating(rating)
            .ratingCount(ratingCount)
            .productCount(productCount)
            .joinedDays(calculateJoinedDays(shop.getJoinDate()))
            .build();
    }

    public record SummaryStatistics(
        Long followerCount,
        Double rating,
        Long ratingCount,
        Long productCount
    ) {}

    public List<ShopSummaryResponse> toSummaryResponseList(
        List<Shop> shops,
        Function<Shop, SummaryStatistics> statisticsProvider
    ) {
        return shops
            .stream()
            .map(shop -> {
                SummaryStatistics statistics = statisticsProvider.apply(shop);
                return toSummaryResponse(
                    shop,
                    statistics.followerCount(),
                    statistics.rating(),
                    statistics.ratingCount(),
                    statistics.productCount()
                );
            })
            .toList();
    }

    private Long calculateJoinedDays(LocalDateTime joinDate) {
        if (joinDate == null) {
            return null;
        }
        return Math.max(0, ChronoUnit.DAYS.between(joinDate, LocalDateTime.now()));
    }
}
