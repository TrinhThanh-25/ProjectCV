package com.example.demo.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.auth.AuthFixtures;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

class CustomUserDetailsServiceIT extends ServiceIntegrationSupport {

    @Autowired
    CustomUserDetailsService service;

    @Test
    void loadUserByUsername_shouldLoadRolesAndPermissionsOutsideTransaction() {
        Long userId = new AuthFixtures(entityManager, transactionManager).passwordUser(
            "encoded-password"
        );
        String username = jdbc.queryForObject(
            "SELECT username FROM users WHERE id=?",
            String.class,
            userId
        );

        UserDetails details = service.loadUserByUsername(username);

        assertThat(details.getUsername()).isEqualTo(username);
        assertThat(details.getPassword()).isEqualTo("encoded-password");
        assertThat(details.getAuthorities())
            .extracting("authority")
            .contains("ROLE_USER", "PROFILE_MANAGE");
    }

    @Test
    void loadUserByUsername_shouldRejectUnknownUsername() {
        assertThrows(UsernameNotFoundException.class, () ->
            service.loadUserByUsername("missing-user")
        );
    }
}
