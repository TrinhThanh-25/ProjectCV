package com.example.demo.cart.dto.request;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
public class CartRequest {
    private LocalDateTime updatedAt;
}
