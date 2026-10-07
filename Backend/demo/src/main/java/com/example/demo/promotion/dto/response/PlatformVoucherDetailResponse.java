package com.example.demo.promotion.dto.response;

import com.example.demo.promotion.enums.DiscountType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PlatformVoucherDetailResponse {
    private Long id;
    private String title;
    private String description;
    private String voucherCode;
    private DiscountType discountType;
    private BigDecimal discountValue;
    private BigDecimal minimumSpend;
    private BigDecimal maximumDiscount;
    private LocalDateTime validFrom;
    private LocalDateTime validUntil;
    private Long remainingSeconds;
    private Integer usageLimit;
    private Integer quantity;
    private Boolean available;
}
