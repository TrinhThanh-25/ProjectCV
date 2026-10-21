package com.example.demo.user.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.user.entity.Role;
import com.example.demo.user.enums.PermissionName;
import com.example.demo.user.enums.RoleName;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RoleRepositoryIT extends RepositoryIntegrationSupport {

    private UserFixtures users;

    @Autowired
    RoleRepository repository;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
    }

    @Test
    void findByRoleName_shouldFetchRolePermissions() {
        Long user = users.user();
        Long roleId = users.role();
        Role role = repository.findByRoleName(RoleName.USER).orElseThrow();

        assertThat(role.getId()).isEqualTo(roleId);
        assertThat(Hibernate.isInitialized(role.getPermissions())).isTrue();
        assertThat(role.getPermissions().getFirst().getPermissionName()).isEqualTo(
            PermissionName.PROFILE_MANAGE
        );
    }

    @Test
    void findByUsersId_shouldFetchOnlyUsersRolesAndPermissions() {
        Long user = users.user();
        Long roleId = users.role();
        flushAndClear();
        List<Role> roles = repository.findByUsersId(user);

        assertThat(roles.size()).isEqualTo(1);
        assertThat(Hibernate.isInitialized(roles.getFirst().getPermissions())).isTrue();
    }

    @Test
    void findByUsersId_shouldReturnEmpty_whenUserHasNoRoles() {
        Long user = users.user();
        jdbc.update("DELETE FROM user_roles WHERE user_id=?", user);
        flushAndClear();

        assertThat(repository.findByUsersId(user)).isEmpty();
    }
}
