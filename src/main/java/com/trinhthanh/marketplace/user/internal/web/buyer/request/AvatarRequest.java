package com.trinhthanh.marketplace.user.internal.web.buyer.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Set the Avatar to one of the caller's own confirmed Images. */
public record AvatarRequest(@NotNull UUID imageId) {}
