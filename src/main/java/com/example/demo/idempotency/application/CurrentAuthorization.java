package com.example.demo.idempotency.application;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Component;

/** Read current security state without stale JPA entities or domain write locks. */
@Component
public class CurrentAuthorization {
    private final JdbcTemplate jdbc;

    public CurrentAuthorization(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void check(Long principal, ProtectedOperation operation) {
        List<String> statuses = jdbc.queryForList("SELECT account_status FROM users WHERE id = ?", String.class, principal);
        if (statuses.size() != 1 || !"ACTIVE".equals(statuses.getFirst())) {
            throw new BadCredentialsException("Current account is not available");
        }
        List<String> permissions = jdbc.queryForList("""
            SELECT DISTINCT p.permission_name FROM user_roles ur
            JOIN role_permissions rp ON rp.role_id = ur.role_id
            JOIN permissions p ON p.id = rp.permission_id WHERE ur.user_id = ?
            """, String.class, principal);
        for (String permission : operation.permissions()) {
            if (!permissions.contains(permission)) {
                throw new AccessDeniedException("Current permission is required");
            }
        }
    }
}
