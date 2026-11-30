package com.trinhthanh.marketplace.user.internal.entity;

/** Whether a User may sign in (CONTEXT.md: Account status). There is no ban and no self-deactivation. */
public enum AccountStatus {
    ACTIVE,
    SUSPENDED
}
