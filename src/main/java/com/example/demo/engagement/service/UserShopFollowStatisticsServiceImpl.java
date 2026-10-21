package com.example.demo.engagement.service;

import com.example.demo.engagement.repository.UserShopFollowRepository;
import com.example.demo.shop.enums.ShopStatus;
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
        return userShopFollowRepository.countByShopId(shopId);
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
}
