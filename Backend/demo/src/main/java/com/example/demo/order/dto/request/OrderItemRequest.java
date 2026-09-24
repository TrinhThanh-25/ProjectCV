package com.example.demo.order.dto.request;

import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;

@Getter
@Setter
public class OrderItemRequest {
    private String productNameSnapshot;
    private String variantOptionsSnapshot;
    private BigDecimal unitPriceSnapshot;
    private Integer quantity;
    private BigDecimal discountAmount;
    private BigDecimal lineTotal;
    private Long orderId;
    private Long productVariantId;
}
