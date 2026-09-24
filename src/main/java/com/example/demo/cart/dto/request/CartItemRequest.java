package com.example.demo.cart.dto.request;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
public class CartItemRequest {
    private Integer quantity;
    private LocalDateTime addedAt;
    private Long productVariantId;
}
