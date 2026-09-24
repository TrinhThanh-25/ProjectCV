package com.example.demo.promotion.dto.request;

import com.example.demo.promotion.enums.RedemptionStatus;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class ShopVoucherRedemptionRequest {
    private BigDecimal appliedDiscount;
    private LocalDateTime redeemedAt;
    private RedemptionStatus redemptionStatus;
    private Long shopVoucherId;
    private Long orderId;
}
