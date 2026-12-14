package com.trinhthanh.marketplace.identity.internal.service.admin;

import com.trinhthanh.marketplace.identity.api.Role;
import org.jspecify.annotations.Nullable;

/** What the Admin list is filtered by. Every field is optional and they combine with AND. {@code text} is trimmed. */
public record AdminUserSearch(
        @Nullable String text,
        @Nullable Role role,
        @Nullable Boolean emailVerified,
        AdminUserSort sort) {}
