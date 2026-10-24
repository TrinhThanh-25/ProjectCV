package com.example.demo.user.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.user.entity.User;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

class UserRepositoryIT extends RepositoryIntegrationSupport {

    private UserFixtures users;

    @Autowired
    UserRepository repository;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
    }

    @Test
    void findById_shouldPreserveInstantAcrossOffsetsAndRetainLocalBirthday() {
        Long id = users.user();
        OffsetDateTime joinedAt = OffsetDateTime.parse("2025-01-02T10:30:00+07:00");
        LocalDateTime birthday = LocalDateTime.of(2000, 1, 2, 0, 0);
        jdbc.update("UPDATE users SET joined_at=?, date_of_birth=? WHERE id=?", joinedAt, birthday, id);
        jdbc.execute("SET LOCAL TIME ZONE 'America/New_York'");
        flushAndClear();

        User user = repository.findById(id).orElseThrow();

        assertThat(user.getJoinedAt()).isEqualTo(Instant.parse("2025-01-02T03:30:00Z"));
        assertThat(user.getDateOfBirth()).isEqualTo(birthday);
    }

    @Test
    void findByUsername_shouldFetchRolesAndPermissions() {
        Long id = users.user();
        String username = jdbc.queryForObject(
            "SELECT username FROM users WHERE id=?",
            String.class,
            id
        );
        String email = jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, id);
        User byUsername = repository.findByUsername(username).orElseThrow();

        assertThat(Hibernate.isInitialized(byUsername.getRoles())).isTrue();
        assertThat(
            Hibernate.isInitialized(byUsername.getRoles().iterator().next().getPermissions())
        ).isTrue();
    }

    @Test
    void existsByUsername_shouldFindRegisteredUsername() {
        Long id = users.user();
        String username = jdbc.queryForObject(
            "SELECT username FROM users WHERE id=?",
            String.class,
            id
        );
        String email = jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, id);

        assertThat(repository.existsByUsername(username)).isTrue();
    }

    @Test
    void existsByEmail_shouldFindRegisteredEmail() {
        Long id = users.user();
        String username = jdbc.queryForObject(
            "SELECT username FROM users WHERE id=?",
            String.class,
            id
        );
        String email = jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, id);

        assertThat(repository.existsByEmail(email)).isTrue();
    }

    @ParameterizedTest(name = "exclude current user={0} → username exists={1}")
    @CsvSource({ "true, false", "false, true" })
    void existsByUsernameAndIdNot_shouldExcludeOnlyCurrentUser(
        boolean currentUser,
        boolean expected
    ) {
        Long id = users.user();
        String username = jdbc.queryForObject(
            "SELECT username FROM users WHERE id=?",
            String.class,
            id
        );
        String email = jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, id);

        assertThat(repository.existsByUsernameAndIdNot(username, currentUser ? id : -1L)).isEqualTo(
            expected
        );
    }

    @ParameterizedTest(name = "exclude current user={0} → email exists={1}")
    @CsvSource({ "true, false", "false, true" })
    void existsByEmailAndIdNot_shouldExcludeOnlyCurrentUser(boolean currentUser, boolean expected) {
        Long id = users.user();
        String username = jdbc.queryForObject(
            "SELECT username FROM users WHERE id=?",
            String.class,
            id
        );
        String email = jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, id);

        assertThat(repository.existsByEmailAndIdNot(email, currentUser ? id : -1L)).isEqualTo(
            expected
        );
    }
}
