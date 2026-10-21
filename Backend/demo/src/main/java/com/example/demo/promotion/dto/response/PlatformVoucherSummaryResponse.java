package com.example.demo.promotion.dto.response;

import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class PlatformVoucherSummaryResponse {

    private Long id;
    private String title;
    private LocalDateTime validFrom;
    private LocalDateTime validUntil;
    private Long remainingSeconds;
    private Integer quantity;
    private Boolean available;
}
