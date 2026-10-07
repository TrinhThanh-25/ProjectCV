package com.example.demo.engagement.service;

import java.util.List;

import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.shop.dto.response.ShopSummaryResponse;

public interface UserShopFollowService {
    List<ShopSummaryResponse> getFollowedShops(Long userId);

    UserShopFollowResponse followShop(Long userId, Long shopId);

    void unfollowShop(Long userId, Long shopId);
}
