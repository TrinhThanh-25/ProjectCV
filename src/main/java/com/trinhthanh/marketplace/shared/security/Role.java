package com.trinhthanh.marketplace.shared.security;

/** The roles a user can hold. Lives in {@code shared} because {@code platform} can't depend on {@code user}. */
public enum Role {
    BUYER,
    SELLER,
    ADMIN
}
