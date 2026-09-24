package com.example.demo.payment.dto.response;

import com.example.demo.payment.enums.RefundStatus;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class RefundResponse {
    private Long id;
    private BigDecimal amount;
    private String reason;
    private RefundStatus refundStatus;
    private LocalDateTime refundedAt;
    private Long orderId;
    private Long paymentId;
    private Long returnRequestId;
}
