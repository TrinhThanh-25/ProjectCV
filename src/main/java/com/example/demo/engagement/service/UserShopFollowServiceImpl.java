package com.example.demo.engagement.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.converter.UserShopFollowConverter;
import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.engagement.repository.UserShopFollowRepository;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.service.ShopService;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserAccountService;

@Service
public class UserShopFollowServiceImpl implements UserShopFollowService {
    private final UserShopFollowRepository userShopFollowRepository;
    private final UserAccountService userAccountService;
    private final ShopService shopService;
    private final UserShopFollowConverter userShopFollowConverter;

    public UserShopFollowServiceImpl(
            UserShopFollowRepository userShopFollowRepository,
            UserAccountService userAccountService,
            ShopService shopService,
            UserShopFollowConverter userShopFollowConverter) {
        this.userShopFollowRepository = userShopFollowRepository;
        this.userAccountService = userAccountService;
        this.shopService = shopService;
        this.userShopFollowConverter = userShopFollowConverter;
    }

    @Override
    public List<ShopSummaryResponse> getFollowedShops(Long userId) {
        return userShopFollowRepository.findFollowedShopsByUserId(userId, ShopStatus.ACTIVE).stream()
                .map(shopService::getShopSummary)
                .toList();
    }

    @Override
    public UserShopFollowResponse followShop(Long userId, Long shopId) {
        User user = userAccountService.getRequiredUser(userId);
        Shop shop = shopService.getActiveShop(shopId);
        if (userShopFollowRepository.existsByUserIdAndShopId(userId, shopId)) {
            throw new IllegalStateException("Shop already followed");
        }
        UserShopFollow userShopFollow = new UserShopFollow();
        userShopFollow.setUser(user);
        userShopFollow.setShop(shop);
        userShopFollow.setFollowedAt(LocalDateTime.now());
        UserShopFollow savedFollow = userShopFollowRepository.save(userShopFollow);
        UserShopFollowResponse response = userShopFollowConverter.toResponse(savedFollow);
        response.setShop(shopService.getShopSummary(shop));
        return response;
    }

    @Override
    public void unfollowShop(Long userId, Long shopId) {
        UserShopFollow userShopFollow = userShopFollowRepository.findByUserIdAndShopId(userId, shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop follow not found"));
        userShopFollowRepository.delete(userShopFollow);
    }

}
