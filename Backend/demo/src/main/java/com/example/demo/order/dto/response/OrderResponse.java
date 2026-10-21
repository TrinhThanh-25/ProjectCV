package com.example.demo.order.dto.response;

import com.example.demo.order.enums.OrderStatus;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.shipping.dto.response.ShipmentResponse;
import java.math.BigDecimal;
import java.time.LocalDateTime;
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
public class OrderResponse {

    private Long id;
    private String orderNumber;
    private LocalDateTime placedAt;
    private OrderStatus orderStatus;
    private BigDecimal merchandiseTotal;
    private BigDecimal discountTotal;
    private BigDecimal shippingFee;
    private BigDecimal payableTotal;
    private String recipientNameSnapshot;
    private String recipientPhoneSnapshot;
    private String deliveryAddressSnapshot;
    private Long checkoutId;
    private Long shopId;
    private List<OrderItemResponse> items;
    private List<ShipmentResponse> shipments;
    private PaymentResponse payment;
}
