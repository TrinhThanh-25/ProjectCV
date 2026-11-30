package com.trinhthanh.marketplace.user.internal.web.buyer;

import java.util.UUID;

/** An Address as its owner sees it. It carries no User ID and no timestamps. */
public record AddressResponse(UUID id, String recipientName, String phone, String line, boolean isDefault) {}
