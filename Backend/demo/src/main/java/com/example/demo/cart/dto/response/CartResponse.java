package com.example.demo.cart.dto.response;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
public class CartResponse {
    private Long id;
    private LocalDateTime updatedAt;
    private Long userId;
}
