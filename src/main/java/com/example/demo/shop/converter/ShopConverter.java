package com.example.demo.shop.converter;

import com.example.demo.shop.dto.request.ShopRequest;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.entity.Shop;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Component;

@Component
public class ShopConverter {

    public Shop toEntity(ShopRequest shopRequest) {
        Shop shop = new Shop();
        shop.setShopName(shopRequest.getShopName());
        shop.setDescription(shopRequest.getDescription());
        shop.setShopStatus(shopRequest.getShopStatus());
        shop.setAddress(shopRequest.getAddress());
        return shop;
    }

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

    public void updateEntity(
            ShopRequest shopRequest,
            Shop shop
    ) {
        shop.setShopName(shopRequest.getShopName());
        shop.setDescription(shopRequest.getDescription());
        shop.setShopStatus(shopRequest.getShopStatus());
        shop.setAddress(shopRequest.getAddress());
    }

    private Long calculateJoinedDays(LocalDateTime joinDate) {
        if (joinDate == null) {
            return null;
        }
        return Math.max(0, ChronoUnit.DAYS.between(joinDate, LocalDateTime.now()));
    }
}
