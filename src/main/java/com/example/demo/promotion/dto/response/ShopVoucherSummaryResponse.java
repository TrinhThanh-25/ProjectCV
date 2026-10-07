package com.example.demo.promotion.dto.response;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ShopVoucherSummaryResponse {
    private Long id;
    private String title;
    private LocalDateTime validFrom;
    private LocalDateTime validUntil;
    private Long remainingSeconds;
    private Boolean available;
}
