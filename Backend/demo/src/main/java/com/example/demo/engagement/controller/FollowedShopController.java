package com.example.demo.engagement.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.engagement.service.UserShopFollowService;
import com.example.demo.shop.dto.response.ShopSummaryResponse;

@RestController
@RequestMapping("/api/me/followed-shops")
@PreAuthorize("hasAuthority('SHOP_FOLLOW_MANAGE')")
public class FollowedShopController {
    private final UserShopFollowService userShopFollowService;

    public FollowedShopController(UserShopFollowService userShopFollowService) {
        this.userShopFollowService = userShopFollowService;
    }

    @GetMapping
    public ResponseEntity<List<ShopSummaryResponse>> getFollowedShops(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        List<ShopSummaryResponse> shopResponses = userShopFollowService.getFollowedShops(userId);
        return ResponseEntity.ok(shopResponses);
    }

    @PostMapping("/{shopId}")
    public ResponseEntity<UserShopFollowResponse> followShop(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long shopId) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        UserShopFollowResponse response = userShopFollowService.followShop(userId, shopId);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{shopId}")
    public ResponseEntity<Void> unfollowShop(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long shopId) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        userShopFollowService.unfollowShop(userId, shopId);
        return ResponseEntity.noContent().build();
    }

}
