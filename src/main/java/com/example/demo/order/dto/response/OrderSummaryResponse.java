package com.example.demo.order.dto.response;

import com.example.demo.order.enums.OrderStatus;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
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
public class OrderSummaryResponse {

    private Long id;
    private String orderNumber;
    private List<OrderItemResponse> items;
    private OrderStatus orderStatus;
    private ShopSummaryResponse shop;
    private BigDecimal payableTotal;
}
