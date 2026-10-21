package com.example.demo.cart.dto.response;

import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.shop.enums.ShopStatus;
import java.math.BigDecimal;
import java.util.List;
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
public class CartShopResponse {

    private Long shopId;
    private String shopName;
    private ShopStatus shopStatus;
    private List<CartItemResponse> items;
    private ShopVoucherSummaryResponse shopVoucher;
    private BigDecimal subtotal;
    private BigDecimal discountTotal;
    private BigDecimal totalPrice;
}
