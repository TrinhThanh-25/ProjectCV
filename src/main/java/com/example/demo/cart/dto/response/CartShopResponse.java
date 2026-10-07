package com.example.demo.cart.dto.response;

import com.example.demo.shop.enums.ShopStatus;
import java.math.BigDecimal;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CartShopResponse {
    private Long shopId;
    private String shopName;
    private ShopStatus shopStatus;
    private List<CartItemResponse> items;
    private Long shopVoucherId;
    private BigDecimal subtotal;
    private BigDecimal discountTotal;
    private BigDecimal totalPrice;
}
