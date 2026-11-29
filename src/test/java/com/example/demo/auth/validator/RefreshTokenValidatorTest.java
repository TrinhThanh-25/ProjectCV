package com.example.demo.auth.validator;

import static com.example.demo.testdata.user.UserTestData.activeUser;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.auth.entity.RefreshSession;
import com.example.demo.auth.entity.RefreshToken;
import com.example.demo.auth.exception.InvalidRefreshTokenException;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RefreshTokenValidatorTest {
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private final RefreshTokenValidator validator = new RefreshTokenValidator();

    @Test
    void validateSession_shouldAcceptUnrevokedUnexpiredSession() {
        RefreshSession session = RefreshSession.builder().expiresAt(NOW.plusSeconds(1)).build();

        assertDoesNotThrow(() -> validator.validateSession(session, NOW));
    }

    @ParameterizedTest(name = "session expiry offset={0}, revoked={1}")
    @CsvSource({ "0,false", "-1,false", "1,true" })
    void validateSession_shouldRejectRevokedOrExpiredSession(int offset, boolean revoked) {
        RefreshSession session = RefreshSession.builder().user(activeUser()).createdAt(NOW.minusSeconds(60))
            .expiresAt(NOW.plusSeconds(offset)).revokedAt(revoked ? NOW : null).build();

        assertThrows(InvalidRefreshTokenException.class, () -> validator.validateSession(session, NOW));
    }

    @Test
    void validateToken_shouldAcceptUnexpiredToken() {
        RefreshToken token = RefreshToken.builder().expiresAt(NOW.plusSeconds(1)).build();

        assertDoesNotThrow(() -> validator.validateToken(token, NOW));
    }

    @ParameterizedTest(name = "token expiry offset={0}")
    @CsvSource({ "0", "-1" })
    void validateToken_shouldRejectAtOrAfterExpiry(int offset) {
        RefreshToken token = RefreshToken.builder().expiresAt(NOW.plusSeconds(offset)).build();

        assertThrows(InvalidRefreshTokenException.class, () -> validator.validateToken(token, NOW));
    }
}
