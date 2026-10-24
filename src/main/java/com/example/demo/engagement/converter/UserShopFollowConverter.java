package com.example.demo.engagement.converter;

import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import org.springframework.stereotype.Component;

@Component
public class UserShopFollowConverter {

    public UserShopFollowResponse toResponse(
        UserShopFollow userShopFollow,
        ShopSummaryResponse shop
    ) {
        return UserShopFollowResponse.builder()
            .id(userShopFollow.getId())
            .followedAt(userShopFollow.getFollowedAt())
            .userId(userShopFollow.getUser() == null ? null : userShopFollow.getUser().getId())
            .shopId(userShopFollow.getShop() == null ? null : userShopFollow.getShop().getId())
            .shop(shop)
            .build();
    }
}
