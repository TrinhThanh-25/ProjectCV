package com.example.demo.engagement.controller;

import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.engagement.service.UserShopFollowService;
import com.example.demo.shop.dto.response.ShopResponse;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/followed-shops")
public class FollowedShopController {
    private final UserShopFollowService userShopFollowService;

    public FollowedShopController(UserShopFollowService userShopFollowService) {
        this.userShopFollowService = userShopFollowService;
    }

    @GetMapping
    public ResponseEntity<List<ShopResponse>> getFollowedShops() {
        Long userId = null;
        List<ShopResponse> shopResponses = userShopFollowService.getFollowedShops(userId);
        return ResponseEntity.ok(shopResponses);
    }

    @GetMapping("/{shopId}")
    public ResponseEntity<UserShopFollowResponse> getShopFollow(
            @PathVariable Long shopId) {
        Long userId = null;
        UserShopFollowResponse response = userShopFollowService.getShopFollow(userId, shopId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{shopId}")
    public ResponseEntity<UserShopFollowResponse> followShop(
            @PathVariable Long shopId) {
        Long userId = null;
        UserShopFollowResponse response = userShopFollowService.followShop(userId, shopId);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{shopId}")
    public ResponseEntity<Void> unfollowShop(
            @PathVariable Long shopId) {
        Long userId = null;
        userShopFollowService.unfollowShop(userId, shopId);
        return ResponseEntity.noContent().build();
    }

}
