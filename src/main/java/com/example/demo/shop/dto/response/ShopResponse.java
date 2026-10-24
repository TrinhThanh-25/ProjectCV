package com.example.demo.shop.dto.response;

import com.example.demo.shop.enums.ShopStatus;
import java.time.Instant;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class ShopResponse {

    private Long id;
    private String shopName;
    private String description;
    private ShopStatus shopStatus;
    private String address;
    private Long profileImageId;
    private Instant joinDate;
    private Long joinedDays;
    private Long ownerId;
    private Long followerCount;
    private Boolean following;
    private Double rating;
    private Long ratingCount;
    private Long productCount;
}
