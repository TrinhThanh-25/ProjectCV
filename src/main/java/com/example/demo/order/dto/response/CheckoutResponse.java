package com.example.demo.order.dto.response;

import com.example.demo.order.enums.CheckoutStatus;
import com.example.demo.order.enums.CurrencyCode;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class CheckoutResponse {
    private Long id;
    private LocalDateTime placedAt;
    private CurrencyCode currency;
    private BigDecimal payableTotal;
    private CheckoutStatus checkoutStatus;
    private Long userId;
}
