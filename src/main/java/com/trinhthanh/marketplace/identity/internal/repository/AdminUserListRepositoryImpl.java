package com.trinhthanh.marketplace.identity.internal.repository;

import com.trinhthanh.marketplace.identity.api.Role;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The {@link AdminUserListRepository} fragment. The text filter uses LIKE on the trigram indexes. */
class AdminUserListRepositoryImpl implements AdminUserListRepository {

    private static final String FROM = " FROM users u WHERE 1 = 1";

    /** The columns of a {@link Row}, read by {@link #rowOf}. */
    private static final String ROW_COLUMNS = """
            SELECT u.id, u.email, u.display_name, u.status, u.created_at,
                   u.email_verified_at IS NOT NULL AS email_verified,
                   ARRAY(SELECT r.role FROM user_roles r WHERE r.user_id = u.id ORDER BY r.role) AS roles
            """;

    private final JdbcClient jdbc;

    AdminUserListRepositoryImpl(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Result findAdminUserPage(Filter filter, String orderBy, int limit, long offset) {
        StringBuilder where = new StringBuilder();
        List<Object> args = new ArrayList<>();
        String text = filter.text();
        Role role = filter.role();
        String status = filter.status();
        Boolean emailVerified = filter.emailVerified();
        if (text != null) {
            String pattern = "%" + escapeLike(text.toLowerCase(Locale.ROOT)) + "%";
            where.append(" AND (u.email LIKE ? OR lower(u.display_name) LIKE ?)");
            args.add(pattern);
            args.add(pattern);
        }
        if (role != null) {
            where.append(" AND EXISTS (SELECT 1 FROM user_roles r WHERE r.user_id = u.id AND r.role = ?)");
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
        List<Row> rows = jdbc.sql(ROW_COLUMNS + FROM + where + " ORDER BY " + orderBy + " LIMIT ? OFFSET ?")
                .params(pageArgs)
                .query((rs, n) -> rowOf(rs))
                .list();
        return new Result(rows, total);
    }

    @Override
    public Optional<DetailRow> findAdminUserDetail(UUID id, Instant now) {
        return jdbc.sql(ROW_COLUMNS + """
                        , u.suspended_at, u.suspension_reason,
                          CASE WHEN u.locked_until > ? THEN u.locked_until END AS login_locked_until,
                          (SELECT max(s.last_used_at) FROM sessions s WHERE s.user_id = u.id) AS last_active_at,
                          u.avatar_image_id
                        FROM users u WHERE u.id = ?
                        """)
                .params(OffsetDateTime.ofInstant(now, ZoneOffset.UTC), id)
                .query((rs, n) -> new DetailRow(
                        rowOf(rs),
                        instantOrNull(rs, "suspended_at"),
                        rs.getString("suspension_reason"),
                        instantOrNull(rs, "login_locked_until"),
                        instantOrNull(rs, "last_active_at"),
                        rs.getObject("avatar_image_id", UUID.class)))
                .optional();
    }

    private static Row rowOf(ResultSet rs) throws SQLException {
        return new Row(
                rs.getObject("id", UUID.class),
                rs.getString("email"),
                rs.getString("display_name"),
                rolesOf(rs.getArray("roles")),
                rs.getString("status"),
                rs.getBoolean("email_verified"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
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
