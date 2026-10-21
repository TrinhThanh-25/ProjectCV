package com.example.demo.engagement.service;

import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import java.util.List;

public interface UserShopFollowService {
    List<ShopSummaryResponse> getFollowedShops(Long userId);

    UserShopFollowResponse followShop(Long userId, Long shopId);

    void unfollowShop(Long userId, Long shopId);
}
