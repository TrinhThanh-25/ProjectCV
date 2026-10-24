package com.example.demo.shop.converter;

import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import com.example.demo.shop.entity.Shop;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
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
            .profileImageId(shop.getProfileImage() == null ? null : shop.getProfileImage().getId())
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
            .profileImageId(shop.getProfileImage() == null ? null : shop.getProfileImage().getId())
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
        Map<Long, SummaryStatistics> statisticsById
    ) {
        return shops
            .stream()
            .map(shop -> {
                SummaryStatistics statistics = statisticsById.get(shop.getId());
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

    private Long calculateJoinedDays(Instant joinDate) {
        if (joinDate == null) {
            return null;
        }
        return Math.max(0, ChronoUnit.DAYS.between(joinDate, Instant.now()));
    }
}
