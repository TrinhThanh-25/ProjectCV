package com.example.demo.shop.converter;

import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import com.example.demo.shop.entity.Shop;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Component;

@Component
public class ShopConverter {

    public ShopResponse toResponse(
            Shop shop,
            Long followerCount,
            Boolean following,
            Double rating,
            Long ratingCount,
            Long productCount) {

        ShopResponse shopResponse = new ShopResponse();
        shopResponse.setId(shop.getId());
        shopResponse.setShopName(shop.getShopName());
        shopResponse.setDescription(shop.getDescription());
        shopResponse.setShopStatus(shop.getShopStatus());
        shopResponse.setAddress(shop.getAddress());
        shopResponse.setProfileImageUrl(shop.getProfileImageUrl());
        shopResponse.setJoinDate(shop.getJoinDate());
        shopResponse.setJoinedDays(calculateJoinedDays(shop.getJoinDate()));
        shopResponse.setOwnerId(shop.getOwner() == null ? null : shop.getOwner().getId());
        shopResponse.setFollowerCount(followerCount);
        shopResponse.setFollowing(following);
        shopResponse.setRating(rating);
        shopResponse.setRatingCount(ratingCount);
        shopResponse.setProductCount(productCount);
        return shopResponse;
    }

    public ShopSummaryResponse toSummaryResponse(
            Shop shop,
            Long followerCount,
            Double rating,
            Long ratingCount,
            Long productCount) {
        ShopSummaryResponse response = new ShopSummaryResponse();
        response.setId(shop.getId());
        response.setShopName(shop.getShopName());
        response.setProfileImageUrl(shop.getProfileImageUrl());
        response.setShopStatus(shop.getShopStatus());
        response.setFollowerCount(followerCount);
        response.setRating(rating);
        response.setRatingCount(ratingCount);
        response.setProductCount(productCount);
        response.setJoinedDays(calculateJoinedDays(shop.getJoinDate()));
        return response;
    }

    private Long calculateJoinedDays(LocalDateTime joinDate) {
        if (joinDate == null) {
            return null;
        }
        return Math.max(0, ChronoUnit.DAYS.between(joinDate, LocalDateTime.now()));
    }
}
