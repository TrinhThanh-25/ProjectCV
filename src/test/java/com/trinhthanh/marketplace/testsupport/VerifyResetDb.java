package com.trinhthanh.marketplace.testsupport;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;

/** Reads the verification, reset-token, session and event-publication rows that the audit tests assert on. */
public final class VerifyResetDb {

    private static final Pattern CODE_IN_EVENT = Pattern.compile("\"code\"\\s*:\\s*\"(\\d{6})\"");
    private static final Pattern TOKEN_IN_EVENT = Pattern.compile("\"token\"\\s*:\\s*\"([A-Za-z0-9_-]+)\"");

    private final JdbcTemplate jdbc;

    public VerifyResetDb(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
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
        return first(
                "select expires_at from email_verification_codes where user_id = (select id from users where email = ?)",
                email);
    }

    public @Nullable Instant resetExpiry(String email) {
        return first(
                "select expires_at from password_reset_tokens where user_id = (select id from users where email = ?)",
                email);
    }

    public @Nullable Instant verifiedAt(String email) {
        return first("select email_verified_at from users where email = ?", email);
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

    private @Nullable Instant first(String sql, String email) {
        List<@Nullable Timestamp> rows = jdbc.query(sql, (rs, row) -> rs.getTimestamp(1), email);
        return rows.isEmpty() || rows.get(0) == null ? null : rows.get(0).toInstant();
    }
}
