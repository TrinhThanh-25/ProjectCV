package com.trinhthanh.marketplace.identity;

import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.modulith.NamedInterface;

/**
 * A User's Profile as {@code identity} stores it (CONTEXT.md: Profile): the display name and the ID of the Avatar
 * Image, or null when there is none.
 */
@NamedInterface("profile")
public record ProfileView(String displayName, @Nullable UUID avatarImageId) {}
