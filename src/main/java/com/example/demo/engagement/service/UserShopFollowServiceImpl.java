package com.example.demo.engagement.service;

import com.example.demo.engagement.converter.UserShopFollowConverter;
import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.engagement.repository.UserShopFollowRepository;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.repository.ShopRepository;
import com.example.demo.shop.service.ShopService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserShopFollowServiceImpl implements UserShopFollowService {
    private final UserShopFollowRepository userShopFollowRepository;
    private final UserRepository userRepository;
    private final ShopRepository shopRepository;
    private final UserShopFollowConverter userShopFollowConverter;
    private final ShopService shopService;

    public UserShopFollowServiceImpl(
            UserShopFollowRepository userShopFollowRepository,
            UserRepository userRepository,
            ShopRepository shopRepository,
            UserShopFollowConverter userShopFollowConverter,
            ShopService shopService) {
        this.userShopFollowRepository = userShopFollowRepository;
        this.userRepository = userRepository;
        this.shopRepository = shopRepository;
        this.userShopFollowConverter = userShopFollowConverter;
        this.shopService = shopService;
    }

    @Override
    public List<ShopResponse> getFollowedShops(Long userId) {
        getUser(userId);
        List<Shop> shops = userShopFollowRepository.findFollowedShopsByUserId(userId);
        return shops.stream()
                .map(shop -> shopService.getShopById(userId, shop.getId()))
                .toList();
    }

    @Override
    public UserShopFollowResponse getShopFollow(Long userId, Long shopId) {
        getUser(userId);
        getShop(shopId);
        UserShopFollow userShopFollow = userShopFollowRepository.findByUserIdAndShopId(userId, shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop follow not found"));
        return userShopFollowConverter.toResponse(userShopFollow);
    }

    @Override
    @Transactional
    public UserShopFollowResponse followShop(Long userId, Long shopId) {
        User user = getUser(userId);
        Shop shop = getShop(shopId);
        if (userShopFollowRepository.findByUserIdAndShopId(userId, shopId).isPresent()) {
            throw new IllegalStateException("Shop already followed");
        }
        UserShopFollow userShopFollow = new UserShopFollow();
        userShopFollow.setUser(user);
        userShopFollow.setShop(shop);
        userShopFollow.setFollowedAt(LocalDateTime.now());
        UserShopFollow savedFollow = userShopFollowRepository.save(userShopFollow);
        return userShopFollowConverter.toResponse(savedFollow);
    }

    @Override
    @Transactional
    public void unfollowShop(Long userId, Long shopId) {
        getUser(userId);
        getShop(shopId);
        UserShopFollow userShopFollow = userShopFollowRepository.findByUserIdAndShopId(userId, shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop follow not found"));
        userShopFollowRepository.delete(userShopFollow);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Shop getShop(Long shopId) {
        return shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found"));
    }
}
