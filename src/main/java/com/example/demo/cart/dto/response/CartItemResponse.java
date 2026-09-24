package com.example.demo.cart.dto.response;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
public class CartItemResponse {
    private Long id;
    private Integer quantity;
    private LocalDateTime addedAt;
    private Long cartId;
    private Long productVariantId;
}
