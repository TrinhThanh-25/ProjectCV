package com.example.demo.order.dto.response;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OrderItemResponse {
    private Long id;
    private String productNameSnapshot;
    private String variantOptionsSnapshot;
    private String imageUrlSnapshot;
    private BigDecimal unitPriceSnapshot;
    private Integer quantity;
    private BigDecimal discountAmount;
    private BigDecimal lineTotal;
    private Long orderId;
    private Long productVariantId;
    private Long productId;
    private Long reviewId;
}
