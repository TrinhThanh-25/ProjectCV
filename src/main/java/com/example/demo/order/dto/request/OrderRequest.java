package com.example.demo.order.dto.request;

import com.example.demo.order.enums.OrderStatus;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class OrderRequest {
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
}
