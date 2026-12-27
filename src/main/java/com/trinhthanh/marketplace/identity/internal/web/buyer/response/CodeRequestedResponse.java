package com.trinhthanh.marketplace.identity.internal.web.buyer.response;

import java.time.Instant;

/** When the Verification code just sent stops working. */
public record CodeRequestedResponse(Instant expiresAt) {}
