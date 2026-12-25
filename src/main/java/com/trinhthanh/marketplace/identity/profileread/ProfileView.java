package com.trinhthanh.marketplace.identity.profileread;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A User's Profile as {@code identity} stores it (CONTEXT.md: Profile): the display name and the ID of the Avatar
 * Image, or null when there is none.
 */
public record ProfileView(String displayName, @Nullable UUID avatarImageId) {}
