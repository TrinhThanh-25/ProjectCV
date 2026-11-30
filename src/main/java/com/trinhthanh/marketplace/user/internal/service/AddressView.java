package com.trinhthanh.marketplace.user.internal.service;

import java.util.UUID;

/** One Address as the web layer shows it. */
public record AddressView(UUID id, String recipientName, String phone, String line, boolean isDefault) {}
