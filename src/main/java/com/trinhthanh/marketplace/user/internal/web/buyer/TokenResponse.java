package com.trinhthanh.marketplace.user.internal.web.buyer;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

/**
 * What login, register and refresh return. {@code refreshToken} is there for a mobile client only: a browser gets it
 * as a cookie and it is never in the body, so unlike other fields this one is left out when empty (api.md#payloads).
 */
public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn,

        @JsonInclude(JsonInclude.Include.NON_NULL) @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Nullable String refreshToken) {}
