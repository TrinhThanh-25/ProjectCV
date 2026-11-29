package com.example.demo.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.auth.dto.response.TokenResponse;
import com.example.demo.auth.exception.InvalidRefreshTokenException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.user.UserFixtures;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;

class RefreshTokenServiceIT extends ServiceIntegrationSupport {
    @Autowired RefreshTokenService service;
    @Autowired JwtDecoder decoder;
    private UserFixtures users;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
    }

    @Test
    void createTokens_shouldCommitOnlyHashedCredentialAndExpectedSessionLifetime() throws Exception {
        Long userId = users.user();
        Instant before = Instant.now();

        TokenResponse tokens = service.createTokens(authenticationFor(userId));

        assertThat(decoder.decode(tokens.getAccessToken()).getClaimAsString("userId")).isEqualTo(userId.toString());
        assertThat(jdbc.queryForObject("SELECT token_hash FROM refresh_tokens", String.class))
            .isEqualTo(hash(tokens.getRefreshToken())).isNotEqualTo(tokens.getRefreshToken());
        assertThat(jdbc.queryForObject("SELECT created_at FROM refresh_sessions", Timestamp.class).toInstant())
            .isBetween(before.minusMillis(1), Instant.now());
        Instant expiry = jdbc.queryForObject("SELECT expires_at FROM refresh_sessions", Timestamp.class).toInstant();
        assertThat(expiry).isBetween(before.plus(Duration.ofDays(30)).minusMillis(1), Instant.now().plus(Duration.ofDays(30)));
        assertThat(tokens.getRefreshTokenExpiresAt()).isBeforeOrEqualTo(expiry);
    }

    @Test
    void refreshTokens_shouldRotateAndCommitConsumption() throws Exception {
        TokenResponse original = service.createTokens(authenticationFor(users.user()));
        UUID sessionId = sessionId(original);
        Timestamp absoluteExpiry = jdbc.queryForObject("SELECT expires_at FROM refresh_sessions WHERE id=?", Timestamp.class, sessionId);

        TokenResponse rotated = service.refreshTokens(original.getRefreshToken());

        assertThat(rotated.getRefreshToken()).isNotEqualTo(original.getRefreshToken());
        assertThat(jdbc.queryForObject("SELECT used_at FROM refresh_tokens WHERE token_hash=?", Timestamp.class,
            hash(original.getRefreshToken()))).isNotNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens WHERE session_id=? AND used_at IS NULL",
            Long.class, sessionId)).isEqualTo(1L);
        assertThat(jdbc.queryForObject("SELECT expires_at FROM refresh_sessions WHERE id=?", Timestamp.class, sessionId))
            .isEqualTo(absoluteExpiry);
    }

    @Test
    void refreshTokens_shouldCommitReuseRevocationAndPreserveOtherSessions() throws Exception {
        Long userId = users.user();
        TokenResponse first = service.createTokens(authenticationFor(userId));
        TokenResponse other = service.createTokens(authenticationFor(userId));
        TokenResponse successor = service.refreshTokens(first.getRefreshToken());

        assertThrows(InvalidRefreshTokenException.class, () -> service.refreshTokens(first.getRefreshToken()));

        assertThat(jdbc.queryForObject("SELECT revoked_at FROM refresh_sessions WHERE id=?", Timestamp.class, sessionId(first)))
            .isNotNull();
        assertThrows(InvalidRefreshTokenException.class, () -> service.refreshTokens(successor.getRefreshToken()));
        assertThat(service.refreshTokens(other.getRefreshToken()).getAccessToken()).isNotBlank();
        // Refresh revocation deliberately does not invalidate the signed access JWT.
        assertThat(decoder.decode(successor.getAccessToken()).getSubject()).isNotBlank();
    }

    @Test
    void refreshTokens_shouldCommitRevocation_whenAccountIsNoLongerEligible() throws Exception {
        Long userId = users.user();
        TokenResponse original = service.createTokens(authenticationFor(userId));
        jdbc.update("UPDATE users SET account_status='INACTIVE' WHERE id=?", userId);

        assertThrows(InvalidRefreshTokenException.class, () -> service.refreshTokens(original.getRefreshToken()));

        assertThat(jdbc.queryForObject("SELECT revoked_at FROM refresh_sessions WHERE id=?", Timestamp.class, sessionId(original)))
            .isNotNull();
    }

    @ParameterizedTest(name = "expired resource={0}")
    @ValueSource(strings = { "refresh_sessions", "refresh_tokens" })
    void refreshTokens_shouldRejectExpiredCredentialWithoutConsumingIt(String table) throws Exception {
        TokenResponse original = service.createTokens(authenticationFor(users.user()));
        Instant now = Instant.now();
        // The table names come exclusively from the fixed test inputs above.
        jdbc.update("UPDATE " + table + " SET created_at=?, expires_at=?",
            Timestamp.from(now.minus(Duration.ofDays(40))), Timestamp.from(now.minusSeconds(1)));

        assertThrows(InvalidRefreshTokenException.class, () -> service.refreshTokens(original.getRefreshToken()));

        assertThat(jdbc.queryForObject("SELECT used_at FROM refresh_tokens", Timestamp.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT revoked_at FROM refresh_sessions", Timestamp.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens", Long.class)).isEqualTo(1L);
    }

    @Test
    void refreshTokens_shouldRollbackConsumption_whenSuccessorInsertFails() throws Exception {
        TokenResponse original = service.createTokens(authenticationFor(users.user()));
        String originalHash = hash(original.getRefreshToken());
        // Container-only fault injection: accept the existing row but reject the successor insert.
        jdbc.execute("ALTER TABLE refresh_tokens ADD CONSTRAINT test_refresh_insert_failure CHECK (token_hash='"
            + originalHash + "')");
        try {
            assertThrows(DataIntegrityViolationException.class, () -> service.refreshTokens(original.getRefreshToken()));

            assertThat(jdbc.queryForObject("SELECT used_at FROM refresh_tokens WHERE token_hash=?", Timestamp.class, originalHash))
                .isNull();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens", Long.class)).isEqualTo(1L);
            assertThat(jdbc.queryForObject("SELECT revoked_at FROM refresh_sessions", Timestamp.class)).isNull();
        } finally {
            jdbc.execute("ALTER TABLE refresh_tokens DROP CONSTRAINT test_refresh_insert_failure");
        }
        assertThat(service.refreshTokens(original.getRefreshToken()).getRefreshToken()).isNotEqualTo(original.getRefreshToken());
    }

    @Test
    void revokeSession_shouldBeIdempotentAndRejectFurtherRefreshes() throws Exception {
        TokenResponse tokens = service.createTokens(authenticationFor(users.user()));

        service.revokeSession(tokens.getRefreshToken());
        Timestamp revokedAt = jdbc.queryForObject("SELECT revoked_at FROM refresh_sessions WHERE id=?", Timestamp.class, sessionId(tokens));
        service.revokeSession(tokens.getRefreshToken());
        service.revokeSession(null);
        service.revokeSession("B".repeat(43));

        assertThat(jdbc.queryForObject("SELECT revoked_at FROM refresh_sessions WHERE id=?", Timestamp.class, sessionId(tokens)))
            .isEqualTo(revokedAt).isNotNull();
        assertThrows(InvalidRefreshTokenException.class, () -> service.refreshTokens(tokens.getRefreshToken()));
    }

    @Test
    void deleteExpiredSessions_shouldRetainConsumedHistoryForActiveSessions() throws Exception {
        TokenResponse original = service.createTokens(authenticationFor(users.user()));
        service.refreshTokens(original.getRefreshToken());
        Instant now = Instant.now();
        jdbc.update("UPDATE refresh_tokens SET created_at=?, expires_at=?, used_at=? WHERE token_hash=?",
            Timestamp.from(now.minus(Duration.ofDays(10))), Timestamp.from(now.minus(Duration.ofDays(3))),
            Timestamp.from(now.minus(Duration.ofDays(4))), hash(original.getRefreshToken()));

        assertThat(service.deleteExpiredSessions()).isZero();

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens", Long.class)).isEqualTo(2L);
        assertThrows(InvalidRefreshTokenException.class, () -> service.refreshTokens(original.getRefreshToken()));
        assertThat(jdbc.queryForObject("SELECT revoked_at FROM refresh_sessions", Timestamp.class)).isNotNull();
    }

    @Test
    void deleteExpiredSessions_shouldCascadeOnlyAfterSessionExpiryAndRetention() throws Exception {
        TokenResponse old = service.createTokens(authenticationFor(users.user()));
        TokenResponse active = service.createTokens(authenticationFor(users.user()));
        Instant now = Instant.now();
        jdbc.update("UPDATE refresh_sessions SET created_at=?, expires_at=? WHERE id=?",
            Timestamp.from(now.minus(Duration.ofDays(40))), Timestamp.from(now.minus(Duration.ofDays(2))), sessionId(old));
        jdbc.update("UPDATE refresh_tokens SET created_at=?, expires_at=? WHERE session_id=?",
            Timestamp.from(now.minus(Duration.ofDays(40))), Timestamp.from(now.minus(Duration.ofDays(33))), sessionId(old));

        assertThat(service.deleteExpiredSessions()).isEqualTo(1);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_sessions", Long.class)).isEqualTo(1L);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens", Long.class)).isEqualTo(1L);
        assertThat(service.refreshTokens(active.getRefreshToken()).getAccessToken()).isNotBlank();
    }

    private Authentication authenticationFor(Long userId) {
        String username = jdbc.queryForObject("SELECT username FROM users WHERE id=?", String.class, userId);
        return UsernamePasswordAuthenticationToken.authenticated(username, null,
            List.of(new SimpleGrantedAuthority("ROLE_USER")));
    }

    private UUID sessionId(TokenResponse tokens) throws Exception {
        return jdbc.queryForObject("SELECT session_id FROM refresh_tokens WHERE token_hash=?", UUID.class,
            hash(tokens.getRefreshToken()));
    }

    private String hash(String token) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    }
}
