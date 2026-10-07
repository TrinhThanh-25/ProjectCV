package com.example.demo.cart.dto.response;

import java.math.BigDecimal;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CartResponse {
    private Long id;
    private List<CartShopResponse> shops;
    private Long platformVoucherId;

    private Integer selectedCount;
    private Integer totalQuantity;

    private BigDecimal merchandiseTotal;
    private BigDecimal shopDiscountTotal;
    private BigDecimal platformDiscountTotal;
    private BigDecimal discountTotal;
    private BigDecimal totalPrice;
}
