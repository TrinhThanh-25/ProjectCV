package com.example.demo.auth.dto.response;

import java.time.Instant;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/** Internal issuance result; raw credentials are written only to HttpOnly cookies. */
@Getter
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class TokenResponse {
    private final String accessToken;
    private final String refreshToken;
    private final Instant refreshTokenExpiresAt;
}
