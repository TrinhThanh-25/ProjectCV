package com.trinhthanh.marketplace.identity.internal.service.admin;

import com.trinhthanh.marketplace.shared.security.Role;
import org.jspecify.annotations.Nullable;

/** What the Admin list is filtered by. {@code status} is an Account status name. Every field is optional and they combine with AND. {@code text} is trimmed. */
public record AdminUserSearch(
        @Nullable String text,
        @Nullable Role role,
        @Nullable String status,
        @Nullable Boolean emailVerified,
        AdminUserSort sort) {}
