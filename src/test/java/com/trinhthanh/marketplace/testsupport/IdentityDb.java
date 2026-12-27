package com.trinhthanh.marketplace.testsupport;

import com.nimbusds.jwt.SignedJWT;
import java.sql.Timestamp;
import java.text.ParseException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;

/** Reads and sets up rows of the identity tables, for tests that need to see or age what the API stored. */
public final class IdentityDb {

    private static final Pattern CODE_IN_EVENT = Pattern.compile("\"code\"\\s*:\\s*\"(\\d{6})\"");
    private static final Pattern TOKEN_IN_EVENT = Pattern.compile("\"token\"\\s*:\\s*\"([A-Za-z0-9_-]+)\"");

    private final JdbcTemplate jdbc;

    public IdentityDb(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public static String sessionIdOf(String accessToken) throws ParseException {
        return (String) SignedJWT.parse(accessToken).getJWTClaimsSet().getClaim("sid");
    }

    public String userId(String email) {
        return jdbc.queryForObject("select id::text from users where email = ?", String.class, email);
    }

    public List<String> sessionIds(String email) {
        return jdbc.query(
                "select id::text from sessions where user_id = ?::uuid order by created_at, id",
                (rs, row) -> rs.getString(1),
                userId(email));
    }

    public void setSessionExpiry(String sessionId, Instant expiresAt) {
        jdbc.update("update sessions set expires_at = ? where id = ?::uuid", Timestamp.from(expiresAt), sessionId);
    }

    public void setSessionRevoked(String sessionId, Instant revokedAt) {
        jdbc.update("update sessions set revoked_at = ? where id = ?::uuid", Timestamp.from(revokedAt), sessionId);
    }

    public Instant sessionExpiry(String sessionId) {
        return instant("select expires_at from sessions where id = ?::uuid", sessionId);
    }

    public Instant sessionLastUsed(String sessionId) {
        return instant("select last_used_at from sessions where id = ?::uuid", sessionId);
    }

    public @Nullable Instant sessionRevokedAt(String sessionId) {
        return nullableInstant("select revoked_at from sessions where id = ?::uuid", sessionId);
    }

    public boolean sessionExists(String sessionId) {
        Integer count =
                jdbc.queryForObject("select count(*) from sessions where id = ?::uuid", Integer.class, sessionId);
        return count != null && count > 0;
    }

    public int tokenCount(String sessionId) {
        Integer count = jdbc.queryForObject(
                "select count(*) from refresh_tokens where session_id = ?::uuid", Integer.class, sessionId);
        return count == null ? 0 : count;
    }

    public int failedLogins(String email) {
        Integer count =
                jdbc.queryForObject("select failed_login_count from users where email = ?", Integer.class, email);
        return count == null ? 0 : count;
    }

    public @Nullable Instant lockedUntil(String email) {
        return nullableInstant("select locked_until from users where email = ?", email);
    }

    public void lockUntil(String email, @Nullable Instant until) {
        jdbc.update(
                "update users set locked_until = ? where email = ?",
                until == null ? null : Timestamp.from(until),
                email);
    }

    /** Gives the User the {@code ADMIN} role. Nothing in the API does this. Their next login carries it. */
    public void grantAdmin(String email) {
        grantRole(email, "ADMIN");
    }

    public void grantRole(String email, String role) {
        jdbc.update(
                "insert into user_roles (user_id, role) values (?::uuid, ?) on conflict do nothing",
                userId(email),
                role);
    }

    /** The User's roles, in alphabetical order. */
    public List<String> roles(String email) {
        return jdbc.query(
                "select role from user_roles where user_id = ?::uuid order by role",
                (rs, row) -> rs.getString(1),
                userId(email));
    }

    /** Marks the email verified without the code, to arrange a verified User. */
    public void markEmailVerified(String email) {
        jdbc.update("update users set email_verified_at = now() where email = ?", email);
    }

    /** Suspends the User directly, to arrange one without an Admin. */
    public void suspend(String email) {
        jdbc.update(
                "update users set status = 'SUSPENDED', suspended_at = now(), suspension_reason = 'arranged'"
                        + " where email = ?",
                email);
    }

    /** Reinstates the User directly, the way an Admin's Reinstatement leaves the row. */
    public void reinstate(String email) {
        jdbc.update(
                "update users set status = 'ACTIVE', suspended_at = null, suspension_reason = null"
                        + " where email = ?",
                email);
    }

    public boolean emailVerified(String email) {
        Boolean verified = jdbc.queryForObject(
                "select email_verified_at is not null from users where email = ?", Boolean.class, email);
        return Boolean.TRUE.equals(verified);
    }

    /** The stored hash of the User's Verification code, or null when they have none. */
    public @Nullable String verificationCodeHash(String email) {
        return jdbc
                .query(
                        "select code_hash from email_verification_codes where user_id = ?::uuid",
                        (rs, row) -> rs.getString(1),
                        userId(email))
                .stream()
                .findFirst()
                .orElse(null);
    }

    /** How many guesses have been counted against the User's Verification code. */
    public int verificationAttempts(String email) {
        Integer attempts = jdbc.queryForObject(
                "select attempts from email_verification_codes where user_id = ?::uuid", Integer.class, userId(email));
        return attempts == null ? 0 : attempts;
    }

    /** The stored hash of the User's Email change code, or null when they have no Pending email. */
    public @Nullable String emailChangeCodeHash(String email) {
        return jdbc
                .query(
                        "select code_hash from email_change_codes where user_id = ?::uuid",
                        (rs, row) -> rs.getString(1),
                        userId(email))
                .stream()
                .findFirst()
                .orElse(null);
    }

    /** The Pending email row of the User: how many wrong codes were counted, or -1 when there is no row. */
    public int emailChangeAttempts(String email) {
        return jdbc
                .query(
                        "select attempts from email_change_codes where user_id = ?::uuid",
                        (rs, row) -> rs.getInt(1),
                        userId(email))
                .stream()
                .findFirst()
                .orElse(-1);
    }

    /** How many Pending email rows the User has (0 or 1). */
    public int emailChangeRows(String email) {
        Integer n = jdbc.queryForObject(
                "select count(*) from email_change_codes where user_id = ?::uuid", Integer.class, userId(email));
        return n == null ? 0 : n;
    }

    /** The address of the User's Pending email row, or null when there is none. */
    public @Nullable String emailChangePendingAddress(String email) {
        return jdbc
                .query(
                        "select pending_email from email_change_codes where user_id = ?::uuid",
                        (rs, row) -> rs.getString(1),
                        userId(email))
                .stream()
                .findFirst()
                .orElse(null);
    }

    /** Arranges a Pending email row that expired at {@code expiresAt}, without going through the endpoint. */
    public void insertEmailChangeCode(String email, String pendingEmail, Instant expiresAt) {
        jdbc.update(
                "insert into email_change_codes (id, user_id, pending_email, code_hash, expires_at, attempts,"
                        + " created_at, updated_at) values (gen_random_uuid(), ?::uuid, ?, repeat('a', 64), ?, 0,"
                        + " ?, ?)",
                userId(email),
                pendingEmail,
                Timestamp.from(expiresAt),
                Timestamp.from(expiresAt),
                Timestamp.from(expiresAt));
    }

    /** The stored SHA-256 of the User's reset token, or null when they have none. */
    public @Nullable String resetTokenHash(String email) {
        return jdbc
                .query(
                        "select token_hash from password_reset_tokens where user_id = ?::uuid",
                        (rs, row) -> rs.getString(1),
                        userId(email))
                .stream()
                .findFirst()
                .orElse(null);
    }

    /** The primary key of the User's stored Reset link. */
    public UUID resetTokenId(String email) {
        return jdbc.queryForObject(
                "select id from password_reset_tokens where user_id = ?::uuid", UUID.class, userId(email));
    }

    public String accountStatus(String email) {
        return jdbc.queryForObject("select status from users where email = ?", String.class, email);
    }

    /** Adds a user row directly, for tests of the cleanup job. Returns its ID. */
    public String insertUser(String email) {
        String id = java.util.UUID.randomUUID().toString();
        jdbc.update(
                "insert into users (id, email, password_hash, display_name, created_at, updated_at, version)"
                        + " values (?::uuid, ?, 'x', 'Seeded', now(), now(), 0)",
                id,
                email);
        return id;
    }

    /** Adds a session and one refresh token directly. Returns the session ID. */
    public String insertSession(String userId, Instant expiresAt, @Nullable Instant revokedAt) {
        String id = java.util.UUID.randomUUID().toString();
        jdbc.update(
                "insert into sessions (id, user_id, last_used_at, expires_at, revoked_at, created_at, updated_at,"
                        + " version) values (?::uuid, ?::uuid, now(), ?, ?, now(), now(), 0)",
                id,
                userId,
                Timestamp.from(expiresAt),
                revokedAt == null ? null : Timestamp.from(revokedAt));
        jdbc.update(
                "insert into refresh_tokens (id, session_id, token_hash, created_at, updated_at)"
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

    public int count(String sql, Object... args) {
        return count(jdbc, sql, args);
    }

    public static int count(JdbcTemplate jdbc, String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    public static String text(JdbcTemplate jdbc, String sql, Object... args) {
        return java.util.Objects.requireNonNull(jdbc.queryForObject(sql, String.class, args));
    }

    public int codeRows(String email) {
        return count(
                "select count(*) from email_verification_codes where user_id = (select id from users where email = ?)",
                email);
    }

    public int resetRows(String email) {
        return count(
                "select count(*) from password_reset_tokens where user_id = (select id from users where email = ?)",
                email);
    }

    public @Nullable Instant codeExpiry(String email) {
        return firstInstant(
                "select expires_at from email_verification_codes where user_id = (select id from users where email = ?)",
                email);
    }

    public @Nullable Instant resetExpiry(String email) {
        return firstInstant(
                "select expires_at from password_reset_tokens where user_id = (select id from users where email = ?)",
                email);
    }

    public @Nullable Instant verifiedAt(String email) {
        return firstInstant("select email_verified_at from users where email = ?", email);
    }

    public int activeSessions(String email) {
        return count(
                "select count(*) from sessions where user_id = (select id from users where email = ?) and revoked_at is null",
                email);
    }

    public int totalSessions(String email) {
        return count("select count(*) from sessions where user_id = (select id from users where email = ?)", email);
    }

    public int publications() {
        return count("select count(*) from event_publication");
    }

    public int incompletePublicationsLike(String fragment) {
        return count(
                "select count(*) from event_publication where completion_date is null and serialized_event like ?",
                "%" + fragment + "%");
    }

    /** The plaintext 6-digit codes of the pending Verification events for the address (ADR-0026), oldest first. */
    public List<String> eventCodes(String email) {
        return jdbc
                .queryForList(
                        "select serialized_event from event_publication where serialized_event like ? order by publication_date",
                        String.class,
                        "%" + email + "%")
                .stream()
                .map(CODE_IN_EVENT::matcher)
                .filter(Matcher::find)
                .map(m -> m.group(1))
                .toList();
    }

    /** The plaintext tokens of the pending Reset events for the address, oldest first. */
    public List<String> eventTokens(String email) {
        return jdbc
                .queryForList(
                        "select serialized_event from event_publication where serialized_event like ? order by publication_date",
                        String.class,
                        "%" + email + "%")
                .stream()
                .map(TOKEN_IN_EVENT::matcher)
                .filter(Matcher::find)
                .map(m -> m.group(1))
                .toList();
    }

    private @Nullable Instant firstInstant(String sql, String email) {
        List<@Nullable Timestamp> rows = jdbc.query(sql, (rs, row) -> rs.getTimestamp(1), email);
        return rows.isEmpty() || rows.get(0) == null ? null : rows.get(0).toInstant();
    }
}
