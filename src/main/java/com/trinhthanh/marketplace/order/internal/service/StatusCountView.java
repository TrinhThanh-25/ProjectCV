package com.trinhthanh.marketplace.order.internal.service;

/** How many of the caller's Orders have this status. */
public record StatusCountView(String status, long count) {}
