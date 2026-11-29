package com.trinhthanh.marketplace.platform.internal.error;

/** One entry of the Problem Details {@code errors[]}: a field (or object) and why it was rejected. */
public record FieldViolation(String field, String message) {}
