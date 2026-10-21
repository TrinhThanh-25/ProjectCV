package com.example.demo.engagement.dto.response;

import com.example.demo.shop.dto.response.ShopSummaryResponse;
import java.time.LocalDateTime;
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
    private LocalDateTime followedAt;
    private Long userId;
    private Long shopId;
    private ShopSummaryResponse shop;
}
