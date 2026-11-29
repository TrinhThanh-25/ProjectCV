package com.example.demo.auth.validator;

import com.example.demo.auth.entity.RefreshSession;
import com.example.demo.auth.entity.RefreshToken;
import com.example.demo.auth.exception.InvalidRefreshTokenException;
import java.time.Instant;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class RefreshTokenValidator {
    private static final Pattern TOKEN_FORMAT = Pattern.compile("[A-Za-z0-9_-]{43}");

    public boolean isTokenFormatValid(String token) {
        return token != null && TOKEN_FORMAT.matcher(token).matches();
    }

    public void validateTokenFormat(String token) {
        if (!isTokenFormatValid(token)) {
            throw new InvalidRefreshTokenException();
        }
    }

    public void validateSession(RefreshSession session, Instant now) {
        if (session.getRevokedAt() != null || !now.isBefore(session.getExpiresAt())) {
            throw new InvalidRefreshTokenException();
        }
    }

    public void validateToken(RefreshToken token, Instant now) {
        if (!now.isBefore(token.getExpiresAt())) {
            throw new InvalidRefreshTokenException();
        }
    }
}
