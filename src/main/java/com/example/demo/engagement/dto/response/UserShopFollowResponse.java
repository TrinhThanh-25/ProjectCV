package com.example.demo.engagement.dto.response;

import com.example.demo.shop.dto.response.ShopSummaryResponse;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class UserShopFollowResponse {

    private Long id;
    private Instant followedAt;
    private Long userId;
    private Long shopId;
    private ShopSummaryResponse shop;
}
