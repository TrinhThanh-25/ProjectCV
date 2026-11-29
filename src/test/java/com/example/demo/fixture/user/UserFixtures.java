package com.example.demo.fixture.user;

import static com.example.demo.testdata.common.UniqueTestData.unique;

import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.user.entity.Address;
import com.example.demo.user.entity.Permission;
import com.example.demo.user.entity.Role;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.PermissionName;
import com.example.demo.user.enums.RoleName;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.transaction.PlatformTransactionManager;

public final class UserFixtures extends JpaFixtureSupport {

    public record AddressOwnership(Long ownerId, Long otherUserId, Long addressId) {}

    public UserFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
    }

    public Long role() {
        return persistFixture(() -> {
            Permission permission = entityManager
                .createQuery(
                    "select p from Permission p where p.permissionName = :name",
                    Permission.class
                )
                .setParameter("name", PermissionName.PROFILE_MANAGE)
                .getResultStream()
                .findFirst()
                .orElse(null);
            if (permission == null) {
                permission = new Permission();
                permission.setPermissionName(PermissionName.PROFILE_MANAGE);
                entityManager.persist(permission);
            }
            Role role = entityManager
                .createQuery("select r from Role r where r.roleName = :name", Role.class)
                .setParameter("name", RoleName.USER)
                .getResultStream()
                .findFirst()
                .orElse(null);
            if (role == null) {
                role = new Role();
                role.setRoleName(RoleName.USER);
                role.setPermissions(new ArrayList<>(List.of(permission)));
                entityManager.persist(role);
            } else if (
                role
                    .getPermissions()
                    .stream()
                    .noneMatch(p -> p.getPermissionName() == PermissionName.PROFILE_MANAGE)
            ) {
                role.getPermissions().add(permission);
            }
            return role.getId();
        });
    }

    public Long user() {
        Long roleId = role();
        return persistFixture(() -> {
            String username = unique("user_");
            User user = User.builder()
                .username(username)
                .email(username + "@example.test")
                .accountStatus(AccountStatus.ACTIVE)
                .joinedAt(Instant.now().minus(1, ChronoUnit.DAYS))
                .roles(new HashSet<>(Set.of(entityManager.getReference(Role.class, roleId))))
                .build();
            entityManager.persist(user);
            return user.getId();
        });
    }

    public Long address(Long userId, boolean isDefault) {
        return persistFixture(() -> {
            Address address = Address.builder()
                .user(entityManager.getReference(User.class, userId))
                .recipientName("Alice")
                .recipientPhone("0901234567")
                .addressText("123 Test Street")
                .isDefault(isDefault)
                .build();
            entityManager.persist(address);
            return address.getId();
        });
    }

    public AddressOwnership addressWithOtherUser() {
        Long ownerId = user();
        Long otherUserId = user();
        return new AddressOwnership(ownerId, otherUserId, address(ownerId, true));
    }
}
