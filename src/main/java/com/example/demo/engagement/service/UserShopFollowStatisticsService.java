package com.example.demo.engagement.service;

import java.util.List;
import java.util.Map;

public interface UserShopFollowStatisticsService {
    Map<Long, Long> getShopFollowerCounts(List<Long> shopIds);

    long getShopFollowerCount(Long shopId);

    long getActiveShopFollowingCount(Long userId);

    boolean isFollowing(Long userId, Long shopId);
}
