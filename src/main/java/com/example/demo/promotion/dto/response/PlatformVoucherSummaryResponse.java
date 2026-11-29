package com.example.demo.promotion.dto.response;

import java.time.Instant;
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

    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private CartEvaluationResponse cartEvaluation;
    private Long id;
    private String title;
    private Instant validFrom;
    private Instant validUntil;
    private Long remainingSeconds;
    private Integer quantity;
    private Boolean available;
}
