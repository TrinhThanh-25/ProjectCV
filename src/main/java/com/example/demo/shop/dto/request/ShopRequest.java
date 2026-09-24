package com.example.demo.shop.dto.request;

import com.example.demo.shop.enums.ShopStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ShopRequest {
    private String shopName;
    private String description;
    private ShopStatus shopStatus;
    private String address;
}
