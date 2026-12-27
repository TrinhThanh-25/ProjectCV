package com.trinhthanh.marketplace.promotion.internal.web.buyer.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A Claim: the code the Buyer typed, in any case. */
public record ClaimRequest(@NotBlank @Size(max = 50) String code) {}
