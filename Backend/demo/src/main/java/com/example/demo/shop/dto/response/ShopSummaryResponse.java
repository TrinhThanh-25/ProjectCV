package com.example.demo.shop.dto.response;

import com.example.demo.shop.enums.ShopStatus;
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
public class ShopSummaryResponse {

    private Long id;
    private String shopName;
    private String profileImageUrl;
    private ShopStatus shopStatus;
    private Long followerCount;
    private Double rating;
    private Long ratingCount;
    private Long productCount;
    private Long joinedDays;
}
