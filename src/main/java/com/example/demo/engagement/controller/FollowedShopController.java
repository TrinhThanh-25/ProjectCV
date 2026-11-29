package com.example.demo.engagement.controller;

import com.example.demo.auth.util.JwtUtils;
import com.example.demo.common.pagination.PaginationSupport;
import com.example.demo.common.response.PageResponse;
import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.engagement.service.UserShopFollowService;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/followed-shops")
@PreAuthorize("hasAuthority('SHOP_FOLLOW_MANAGE')")
public class FollowedShopController {

    private static final Map<String, String> SORT_FIELDS = Map.of(
        "id", "shop.id", "followedAt", "followedAt", "shopName", "shop.shopName"
    );

    private final UserShopFollowService userShopFollowService;

    public FollowedShopController(UserShopFollowService userShopFollowService) {
        this.userShopFollowService = userShopFollowService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<ShopSummaryResponse>> getFollowedShops(
            @AuthenticationPrincipal Jwt jwt,
            @PageableDefault(size = 20, sort = "followedAt", direction = Sort.Direction.DESC)
                    Pageable pageable,
            @RequestParam MultiValueMap<String, String> parameters) {
        com.example.demo.common.validation.FilterParameters.validate(
                parameters,
                com.example.demo.common.validation.FilterParameters.allowed(),
                java.util.Set.of("sort"));
        Long userId = JwtUtils.getUserId(jwt);
        PageResponse<ShopSummaryResponse> shopResponses = userShopFollowService.getFollowedShops(
            userId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters)
        );
        return ResponseEntity.ok(shopResponses);
    }

    @PostMapping("/{shopId}")
    public ResponseEntity<UserShopFollowResponse> followShop(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long shopId
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        UserShopFollowResponse response = userShopFollowService.followShop(userId, shopId);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{shopId}")
    public ResponseEntity<Void> unfollowShop(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long shopId
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        userShopFollowService.unfollowShop(userId, shopId);
        return ResponseEntity.noContent().build();
    }
}
