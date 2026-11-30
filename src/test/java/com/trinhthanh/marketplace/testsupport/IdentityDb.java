package com.trinhthanh.marketplace.testsupport;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

/** Reads and sets up rows of the {@code identity} schema, for tests that need to see or age what the API stored. */
public final class IdentityDb {

    private final JdbcTemplate jdbc;

    public IdentityDb(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public String userId(String email) {
        return jdbc.queryForObject("select id::text from identity.users where email = ?", String.class, email);
    }

    /** The User's roles, in alphabetical order. */
    public List<String> roles(String email) {
        return jdbc.query(
                "select role from identity.user_roles where user_id = ?::uuid order by role",
                (rs, row) -> rs.getString(1),
                userId(email));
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
}
