package com.example.demo.engagement.dto.response;

import com.example.demo.shop.dto.response.ShopSummaryResponse;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserShopFollowResponse {
    private Long id;
    private LocalDateTime followedAt;
    private Long userId;
    private Long shopId;
    private ShopSummaryResponse shop;
}
