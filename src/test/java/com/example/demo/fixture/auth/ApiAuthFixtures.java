package com.example.demo.fixture.auth;

import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.user.entity.Permission;
import com.example.demo.user.entity.Role;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.PermissionName;
import com.example.demo.user.enums.RoleName;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.transaction.PlatformTransactionManager;

/** Real local authorities used by the JWT authentication filter in API tests. */
public final class ApiAuthFixtures extends JpaFixtureSupport {

    public ApiAuthFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
    }

    public Long user(PermissionName... permissions) {
        Long userId = new UserFixtures(entityManager, transactionManager).user();
        defaultUserRole(permissions);
        return userId;
    }

    /** Seed reference authorities without creating a user or bypassing HTTP registration. */
    public void defaultUserRole(PermissionName... permissions) {
        Long roleId = new UserFixtures(entityManager, transactionManager).role();
        persistFixture(() -> {
            Role role = entityManager.find(Role.class, roleId);
            List<Permission> granted = new ArrayList<>();
            for (PermissionName name : permissions) {
                Permission permission = entityManager
                    .createQuery(
                        "SELECT p FROM Permission p WHERE p.permissionName = :name",
                        Permission.class
                    )
                    .setParameter("name", name)
                    .getResultStream()
                    .findFirst()
                    .orElse(null);
                if (permission == null) {
                    permission = new Permission();
                    permission.setPermissionName(name);
                    entityManager.persist(permission);
                }
                granted.add(permission);
            }
            role.setPermissions(granted);
            return null;
        });
    }

    public Long admin() {
        Long userId = user();
        return persistFixture(() -> {
            Role role = entityManager
                .createQuery("SELECT r FROM Role r WHERE r.roleName = :name", Role.class)
                .setParameter("name", RoleName.ADMIN)
                .getResultStream()
                .findFirst()
                .orElse(null);
            if (role == null) {
                role = new Role();
                role.setRoleName(RoleName.ADMIN);
                role.setPermissions(new ArrayList<>());
                entityManager.persist(role);
            }
            role.setPermissions(new ArrayList<>());
            entityManager.find(User.class, userId).setRoles(new HashSet<>(Set.of(role)));
            return userId;
        });
    }
}
