package com.trinhthanh.marketplace.catalog.internal.entity.enums;

/** Where a Product is in its life (CONTEXT.md: Product). Never deleted, only {@code ARCHIVED}. */
public enum ProductStatus {
    ACTIVE,
    HIDDEN,
    ARCHIVED
}
