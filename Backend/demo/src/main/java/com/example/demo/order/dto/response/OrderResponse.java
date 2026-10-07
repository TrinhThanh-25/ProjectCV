package com.example.demo.order.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.example.demo.order.enums.CurrencyCode;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.shipping.dto.response.ShipmentResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OrderResponse {
    private Long id;
    private String orderNumber;
    private LocalDateTime placedAt;
    private OrderStatus orderStatus;
    private BigDecimal merchandiseTotal;
    private BigDecimal discountTotal;
    private BigDecimal shippingFee;
    private BigDecimal payableTotal;
    private CurrencyCode currency;
    private String recipientNameSnapshot;
    private String recipientPhoneSnapshot;
    private String deliveryAddressSnapshot;
    private Long checkoutId;
    private Long shopId;
    private List<OrderItemResponse> items;
    private List<ShipmentResponse> shipments;
    private PaymentResponse payment;
}
