package com.example.demo.order.dto.request;

import com.example.demo.order.enums.CheckoutStatus;
import com.example.demo.order.enums.CurrencyCode;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class CheckoutRequest {
    private LocalDateTime placedAt;
    private CurrencyCode currency;
    private BigDecimal payableTotal;
    private CheckoutStatus checkoutStatus;
}
