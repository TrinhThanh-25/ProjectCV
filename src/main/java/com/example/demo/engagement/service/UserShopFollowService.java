package com.example.demo.engagement.service;

import com.example.demo.common.response.PageResponse;
import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import org.springframework.data.domain.Pageable;

public interface UserShopFollowService {
    PageResponse<ShopSummaryResponse> getFollowedShops(Long userId, Pageable pageable);

    UserShopFollowResponse followShop(Long userId, Long shopId);

    void unfollowShop(Long userId, Long shopId);
}
