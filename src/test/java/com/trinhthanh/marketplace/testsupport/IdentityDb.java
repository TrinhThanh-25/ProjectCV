package com.trinhthanh.marketplace.testsupport;

import com.nimbusds.jwt.SignedJWT;
import java.sql.Timestamp;
import java.text.ParseException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;

/** Reads and sets up rows of the {@code identity} schema, for tests that need to see or age what the API stored. */
public final class IdentityDb {

    private final JdbcTemplate jdbc;

    public IdentityDb(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public static String sessionIdOf(String accessToken) throws ParseException {
        return (String) SignedJWT.parse(accessToken).getJWTClaimsSet().getClaim("sid");
    }

    public String userId(String email) {
        return jdbc.queryForObject("select id::text from identity.users where email = ?", String.class, email);
    }

    public List<String> sessionIds(String email) {
        return jdbc.query(
                "select id::text from identity.sessions where user_id = ?::uuid order by created_at, id",
                (rs, row) -> rs.getString(1),
                userId(email));
    }

    public void setSessionExpiry(String sessionId, Instant expiresAt) {
        jdbc.update(
                "update identity.sessions set expires_at = ? where id = ?::uuid", Timestamp.from(expiresAt), sessionId);
    }

    public void setSessionRevoked(String sessionId, Instant revokedAt) {
        jdbc.update(
                "update identity.sessions set revoked_at = ? where id = ?::uuid", Timestamp.from(revokedAt), sessionId);
    }

    public Instant sessionExpiry(String sessionId) {
        return instant("select expires_at from identity.sessions where id = ?::uuid", sessionId);
    }

    public Instant sessionLastUsed(String sessionId) {
        return instant("select last_used_at from identity.sessions where id = ?::uuid", sessionId);
    }

    public @Nullable Instant sessionRevokedAt(String sessionId) {
        return nullableInstant("select revoked_at from identity.sessions where id = ?::uuid", sessionId);
    }

    public boolean sessionExists(String sessionId) {
        Integer count = jdbc.queryForObject(
                "select count(*) from identity.sessions where id = ?::uuid", Integer.class, sessionId);
        return count != null && count > 0;
    }

    public int tokenCount(String sessionId) {
        Integer count = jdbc.queryForObject(
                "select count(*) from identity.refresh_tokens where session_id = ?::uuid", Integer.class, sessionId);
        return count == null ? 0 : count;
    }

    public int failedLogins(String email) {
        Integer count = jdbc.queryForObject(
                "select failed_login_count from identity.users where email = ?", Integer.class, email);
        return count == null ? 0 : count;
    }

    public @Nullable Instant lockedUntil(String email) {
        return nullableInstant("select locked_until from identity.users where email = ?", email);
    }

    public void lockUntil(String email, @Nullable Instant until) {
        jdbc.update(
                "update identity.users set locked_until = ? where email = ?",
                until == null ? null : Timestamp.from(until),
                email);
    }

    /** The User's roles, in alphabetical order. */
    public List<String> roles(String email) {
        return jdbc.query(
                "select role from identity.user_roles where user_id = ?::uuid order by role",
                (rs, row) -> rs.getString(1),
                userId(email));
    }

    public boolean emailVerified(String email) {
        Boolean verified = jdbc.queryForObject(
                "select email_verified_at is not null from identity.users where email = ?", Boolean.class, email);
        return Boolean.TRUE.equals(verified);
    }

    /** The stored hash of the User's Verification code, or null when they have none. */
    public @Nullable String verificationCodeHash(String email) {
        return jdbc
                .query(
                        "select code_hash from identity.email_verification_codes where user_id = ?::uuid",
                        (rs, row) -> rs.getString(1),
                        userId(email))
                .stream()
                .findFirst()
                .orElse(null);
    }

    /** How many guesses have been counted against the User's Verification code. */
    public int verificationAttempts(String email) {
        Integer attempts = jdbc.queryForObject(
                "select attempts from identity.email_verification_codes where user_id = ?::uuid",
                Integer.class,
                userId(email));
        return attempts == null ? 0 : attempts;
    }

    /** The stored SHA-256 of the User's reset token, or null when they have none. */
    public @Nullable String resetTokenHash(String email) {
        return jdbc
                .query(
                        "select token_hash from identity.password_reset_tokens where user_id = ?::uuid",
                        (rs, row) -> rs.getString(1),
                        userId(email))
                .stream()
                .findFirst()
                .orElse(null);
    }

    /** The primary key of the User's stored Reset link. */
    public UUID resetTokenId(String email) {
        return jdbc.queryForObject(
                "select id from identity.password_reset_tokens where user_id = ?::uuid", UUID.class, userId(email));
    }

    /** Adds a user row directly, for tests of the cleanup job. Returns its ID. */
    public String insertUser(String email) {
        String id = java.util.UUID.randomUUID().toString();
        jdbc.update(
                "insert into identity.users (id, email, password_hash, display_name, created_at, updated_at, version)"
                        + " values (?::uuid, ?, 'x', 'Seeded', now(), now(), 0)",
                id,
                email);
        return id;
    }

    /** Adds a session and one refresh token directly. Returns the session ID. */
    public String insertSession(String userId, Instant expiresAt, @Nullable Instant revokedAt) {
        String id = java.util.UUID.randomUUID().toString();
        jdbc.update(
                "insert into identity.sessions (id, user_id, last_used_at, expires_at, revoked_at, created_at, updated_at,"
                        + " version) values (?::uuid, ?::uuid, now(), ?, ?, now(), now(), 0)",
                id,
                userId,
                Timestamp.from(expiresAt),
                revokedAt == null ? null : Timestamp.from(revokedAt));
        jdbc.update(
                "insert into identity.refresh_tokens (id, session_id, token_hash, created_at, updated_at)"
                        + " values (?::uuid, ?::uuid, ?, now(), now())",
                java.util.UUID.randomUUID().toString(),
                id,
                java.util.UUID.randomUUID().toString().replace("-", ""));
        return id;
    }

    private Instant instant(String sql, String arg) {
        Instant value = nullableInstant(sql, arg);
        if (value == null) {
            throw new IllegalStateException("No value for " + sql);
        }
        return value;
    }

    private @Nullable Instant nullableInstant(String sql, String arg) {
        Timestamp value = jdbc.queryForObject(sql, Timestamp.class, arg);
        return value == null ? null : value.toInstant();
    }
}
