package com.trinhthanh.marketplace.user.internal.repository;

import com.trinhthanh.marketplace.shared.security.Role;
import java.sql.Array;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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
            where.append(" AND EXISTS (SELECT 1 FROM identity.user_role r WHERE r.user_id = u.id AND r.role = ?)");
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
                               ARRAY(SELECT r.role FROM identity.user_role r WHERE r.user_id = u.id ORDER BY r.role) AS roles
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
