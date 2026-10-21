package com.example.demo.engagement.service;

public interface UserShopFollowStatisticsService {
    long getShopFollowerCount(Long shopId);

    long getActiveShopFollowingCount(Long userId);

    boolean isFollowing(Long userId, Long shopId);
}
