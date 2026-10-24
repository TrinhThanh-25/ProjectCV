package com.example.demo.engagement.service;

import com.example.demo.common.converter.PageConverter;
import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.common.response.PageResponse;
import com.example.demo.engagement.converter.UserShopFollowConverter;
import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.engagement.repository.UserShopFollowRepository;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.service.ShopService;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserShopFollowServiceImpl implements UserShopFollowService {

    private final UserShopFollowRepository userShopFollowRepository;
    private final UserService userService;
    private final ShopService shopService;
    private final UserShopFollowConverter userShopFollowConverter;

    public UserShopFollowServiceImpl(
        UserShopFollowRepository userShopFollowRepository,
        UserService userService,
        ShopService shopService,
        UserShopFollowConverter userShopFollowConverter
    ) {
        this.userShopFollowRepository = userShopFollowRepository;
        this.userService = userService;
        this.shopService = shopService;
        this.userShopFollowConverter = userShopFollowConverter;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ShopSummaryResponse> getFollowedShops(Long userId, Pageable pageable) {
        userService.getUserEntity(userId);
        Page<UserShopFollow> follows = userShopFollowRepository.findByUserIdAndShopShopStatus(
            userId, ShopStatus.ACTIVE, pageable
        );
        List<Shop> shops = follows.getContent().stream().map(UserShopFollow::getShop).toList();
        return PageConverter.toResponse(follows, shopService.getShopSummaries(shops));
    }

    @Override
    @Transactional
    public UserShopFollowResponse followShop(Long userId, Long shopId) {
        User user = userService.getUserEntity(userId);
        Shop shop = shopService.getShopEntity(shopId);
        validateNotFollowing(userId, shopId);
        UserShopFollow userShopFollow = new UserShopFollow();
        userShopFollow.setUser(user);
        userShopFollow.setShop(shop);
        userShopFollow.setFollowedAt(Instant.now());
        UserShopFollow savedFollow = userShopFollowRepository.save(userShopFollow);
        return userShopFollowConverter.toResponse(savedFollow, shopService.getShopSummary(shop));
    }

    @Override
    @Transactional
    public void unfollowShop(Long userId, Long shopId) {
        UserShopFollow userShopFollow = getFollowEntity(userId, shopId);
        userShopFollowRepository.delete(userShopFollow);
    }

    private void validateNotFollowing(Long userId, Long shopId) {
        if (userShopFollowRepository.existsByUserIdAndShopId(userId, shopId)) {
            throw new BusinessConflictException("Shop already followed");
        }
    }

    private UserShopFollow getFollowEntity(Long userId, Long shopId) {
        return userShopFollowRepository
            .findByUserIdAndShopId(userId, shopId)
            .orElseThrow(() -> new ResourceNotFoundException("Shop follow not found"));
    }
}
