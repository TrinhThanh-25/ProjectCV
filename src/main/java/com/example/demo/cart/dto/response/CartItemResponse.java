package com.example.demo.cart.dto.response;

import java.math.BigDecimal;

import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.shop.enums.ShopStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CartItemResponse {
    private Long id;
    private Integer quantity;
    private Boolean isSelected;
    private Long productVariantId;
    private String productVariantName;
    private Long productId;
    private String productName;
    private BigDecimal unitPrice;
    private BigDecimal totalPrice;

    private Integer availableStock;
    private ProductStatus productStatus;
    private ShopStatus shopStatus;

    private Boolean isSoldOut;
    private Boolean isPurchasable;

    private Long shopId;
    private String shopName;
}
