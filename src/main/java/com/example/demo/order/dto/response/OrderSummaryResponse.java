package com.example.demo.order.dto.response;

import java.math.BigDecimal;
import java.util.List;

import com.example.demo.order.enums.OrderStatus;
import com.example.demo.shop.dto.response.ShopSummaryResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OrderSummaryResponse {
    private Long id;
    private String orderNumber;
    private List<OrderItemResponse> items;
    private OrderStatus orderStatus;
    private ShopSummaryResponse shop;
    private BigDecimal payableTotal;
}
