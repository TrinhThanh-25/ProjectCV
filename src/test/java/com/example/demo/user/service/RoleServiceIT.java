package com.example.demo.user.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.enums.PermissionName;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RoleServiceIT extends ServiceIntegrationSupport {

    private UserFixtures users;

    @Autowired
    RoleService service;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
    }

    @Test
    void getUserRoles_shouldIncludeNestedPermissions() {
        Long user = users.user();
        List<RoleResponse> roles = service.getUserRoles(user);

        assertThat(roles.size()).isEqualTo(1);
        assertThat(roles.getFirst().getPermissions().getFirst().getPermissionName()).isEqualTo(
            PermissionName.PROFILE_MANAGE
        );
    }
}
