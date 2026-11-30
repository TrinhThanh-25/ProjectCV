package com.trinhthanh.marketplace.user.internal.web.buyer;

import java.time.Instant;

/** When the Verification code just sent stops working. */
public record CodeRequestedResponse(Instant expiresAt) {}
