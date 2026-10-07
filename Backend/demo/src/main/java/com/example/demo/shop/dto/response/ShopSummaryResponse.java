package com.example.demo.shop.dto.response;

import com.example.demo.shop.enums.ShopStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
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
