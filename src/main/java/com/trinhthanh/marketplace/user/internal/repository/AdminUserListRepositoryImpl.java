package com.trinhthanh.marketplace.user.internal.repository;

import com.trinhthanh.marketplace.shared.security.Role;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The {@link AdminUserListRepository} fragment. The text filter uses LIKE on the trigram indexes. */
class AdminUserListRepositoryImpl implements AdminUserListRepository {

    private static final String FROM = " FROM identity.users u WHERE 1 = 1";

    /** The columns of a {@link Row}, read by {@link #rowOf}. */
    private static final String ROW_COLUMNS = """
            SELECT u.id, u.email, u.display_name, u.status, u.created_at,
                   u.email_verified_at IS NOT NULL AS email_verified,
                   ARRAY(SELECT r.role FROM identity.user_roles r WHERE r.user_id = u.id ORDER BY r.role) AS roles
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
        List<Row> rows = jdbc.sql(ROW_COLUMNS + FROM + where + " ORDER BY " + orderBy + " LIMIT ? OFFSET ?")
                .params(pageArgs)
                .query((rs, n) -> rowOf(rs))
                .list();
        return new Result(rows, total);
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
