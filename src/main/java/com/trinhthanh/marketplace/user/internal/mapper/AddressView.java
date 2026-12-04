package com.trinhthanh.marketplace.user.internal.mapper;

import java.util.UUID;

/**
 * One Address as the services hand it to the web layer. It lives beside {@link AddressMapper} because a mapper may
 * reach only entities and web DTOs (architecture.md#module-structure).
 */
public record AddressView(UUID id, String recipientName, String phone, String line, boolean isDefault) {}
