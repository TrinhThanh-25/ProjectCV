package com.example.demo.engagement.service.impl;

import com.example.demo.common.repository.EntityCount;
import com.example.demo.engagement.repository.UserShopFollowRepository;
import com.example.demo.engagement.service.UserShopFollowStatisticsService;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserShopFollowStatisticsServiceImpl implements UserShopFollowStatisticsService {

    private final UserShopFollowRepository userShopFollowRepository;

    @Override
    @Transactional(readOnly = true)
    public long getShopFollowerCount(Long shopId) {
        return getShopFollowerCounts(List.of(shopId)).getOrDefault(shopId, 0L);
    }

    @Override
    @Transactional(readOnly = true)
    public long getActiveShopFollowingCount(Long userId) {
        return userShopFollowRepository.countByUserIdAndShopShopStatus(userId, ShopStatus.ACTIVE);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isFollowing(Long userId, Long shopId) {
        return userId != null && userShopFollowRepository.existsByUserIdAndShopId(userId, shopId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Long> getShopFollowerCounts(List<Long> shopIds) {
        if (shopIds.isEmpty()) {
            return Map.of();
        }
        return userShopFollowRepository.countFollowersByShopIds(shopIds).stream()
            .collect(Collectors.toMap(EntityCount::getId, EntityCount::getCount));
    }
}
