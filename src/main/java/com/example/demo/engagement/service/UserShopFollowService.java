package com.example.demo.engagement.service;

import java.util.List;

import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.shop.dto.response.ShopResponse;

public interface UserShopFollowService {
    List<ShopResponse> getFollowedShops(Long userId);

    UserShopFollowResponse getShopFollow(Long userId, Long shopId);

    UserShopFollowResponse followShop(Long userId, Long shopId);

    void unfollowShop(Long userId, Long shopId);
}
