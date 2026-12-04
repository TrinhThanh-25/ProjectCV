package com.trinhthanh.marketplace.user.internal.repository;

import com.trinhthanh.marketplace.shared.security.Role;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * The Admin user list as a read-only projection (persistence.md): two statements, one for the page and one for the
 * count, no entities. The text filter uses LIKE on the trigram indexes.
 */
@Repository
public class AdminUserListQuery {

    private static final String FROM = " FROM identity.users u WHERE 1 = 1";

    private final JdbcClient jdbc;

    public AdminUserListQuery(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** The filters of the list. {@code text} is already trimmed; {@code status} is an Account status name. */
    public record Filter(
            @Nullable String text,
            @Nullable Role role,
            @Nullable String status,
            @Nullable Boolean emailVerified) {}

    /** One row. {@code status} is the stored Account status name. */
    public record Row(
            UUID id,
            String email,
            String displayName,
            List<Role> roles,
            String status,
            boolean emailVerified,
            Instant createdAt) {

        public Row {
            roles = List.copyOf(roles);
        }
    }

    /** One User with what only the detail shows. {@code loginLockedUntil} is already null once the lock has run out. */
    public record DetailRow(
            Row row,
            @Nullable Instant suspendedAt,
            @Nullable String suspensionReason,
            @Nullable Instant loginLockedUntil,
            @Nullable Instant lastActiveAt) {}

    public record Result(List<Row> rows, long total) {

        public Result {
            rows = List.copyOf(rows);
        }
    }

    /** {@code orderBy} is an ORDER BY list chosen by the caller from a fixed set, never user input. */
    public Result find(Filter filter, String orderBy, int limit, long offset) {
        StringBuilder where = new StringBuilder();
        List<Object> args = new ArrayList<>();
        String text = filter.text();
        Role role = filter.role();
        String status = filter.status();
        Boolean emailVerified = filter.emailVerified();
        if (text != null) {
            String pattern = "%" + escapeLike(text.toLowerCase(java.util.Locale.ROOT)) + "%";
            where.append(" AND (u.email LIKE ? OR lower(u.display_name) LIKE ?)");
            args.add(pattern);
            args.add(pattern);
        }
        if (role != null) {
            where.append(" AND EXISTS (SELECT 1 FROM identity.user_roles r WHERE r.user_id = u.id AND r.role = ?)");
            args.add(role.name());
        }
        if (status != null) {
            where.append(" AND u.status = ?");
            args.add(status);
        }
        if (emailVerified != null) {
            where.append(emailVerified ? " AND u.email_verified_at IS NOT NULL" : " AND u.email_verified_at IS NULL");
        }

        Long total = jdbc.sql("SELECT count(*)" + FROM + where)
                .params(args)
                .query(Long.class)
                .single();

        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(limit);
        pageArgs.add(offset);
        List<Row> rows = jdbc.sql("""
                        SELECT u.id, u.email, u.display_name, u.status, u.created_at,
                               u.email_verified_at IS NOT NULL AS email_verified,
                               ARRAY(SELECT r.role FROM identity.user_roles r WHERE r.user_id = u.id ORDER BY r.role) AS roles
                        """ + FROM + where + " ORDER BY " + orderBy + " LIMIT ? OFFSET ?")
                .params(pageArgs)
                .query((rs, n) -> new Row(
                        rs.getObject("id", UUID.class),
                        rs.getString("email"),
                        rs.getString("display_name"),
                        rolesOf(rs.getArray("roles")),
                        rs.getString("status"),
                        rs.getBoolean("email_verified"),
                        rs.getObject("created_at", java.time.OffsetDateTime.class)
                                .toInstant()))
                .list();
        return new Result(rows, total);
    }

    /** One User's detail, or empty for an unknown ID. A lock that ended before {@code now} reads as null. */
    public Optional<DetailRow> findDetail(UUID id, Instant now) {
        return jdbc.sql("""
                        SELECT u.id, u.email, u.display_name, u.status, u.created_at,
                               u.email_verified_at IS NOT NULL AS email_verified,
                               ARRAY(SELECT r.role FROM identity.user_roles r WHERE r.user_id = u.id ORDER BY r.role) AS roles,
                               u.suspended_at, u.suspension_reason,
                               CASE WHEN u.locked_until > ? THEN u.locked_until END AS login_locked_until,
                               (SELECT max(s.last_used_at) FROM identity.sessions s WHERE s.user_id = u.id) AS last_active_at
                        FROM identity.users u WHERE u.id = ?
                        """)
                .params(OffsetDateTime.ofInstant(now, ZoneOffset.UTC), id)
                .query((rs, n) -> new DetailRow(
                        new Row(
                                rs.getObject("id", UUID.class),
                                rs.getString("email"),
                                rs.getString("display_name"),
                                rolesOf(rs.getArray("roles")),
                                rs.getString("status"),
                                rs.getBoolean("email_verified"),
                                rs.getObject("created_at", OffsetDateTime.class).toInstant()),
                        instantOrNull(rs, "suspended_at"),
                        rs.getString("suspension_reason"),
                        instantOrNull(rs, "login_locked_until"),
                        instantOrNull(rs, "last_active_at")))
                .optional();
    }

    private static @Nullable Instant instantOrNull(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static List<Role> rolesOf(Array array) throws SQLException {
        Object[] names = (Object[]) array.getArray();
        List<Role> roles = new ArrayList<>(names.length);
        for (Object name : names) {
            roles.add(Role.valueOf((String) name));
        }
        return roles;
    }

    /** Makes the user's text literal in a LIKE pattern: {@code \}, {@code %} and {@code _} lose their meaning. */
    static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
