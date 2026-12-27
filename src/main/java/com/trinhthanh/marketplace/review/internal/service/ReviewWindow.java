package com.trinhthanh.marketplace.review.internal.service;

import java.time.Duration;

/** How long after its Order's completion an Order item can be reviewed (CONTEXT.md: Review window). */
public record ReviewWindow(Duration value) {}
