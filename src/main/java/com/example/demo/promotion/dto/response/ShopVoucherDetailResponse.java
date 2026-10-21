package com.example.demo.promotion.dto.response;

import com.example.demo.promotion.enums.DiscountType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ShopVoucherDetailResponse {

    private Long id;
    private Long shopId;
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
    private Integer remainingUsage;
    private Boolean available;
}
