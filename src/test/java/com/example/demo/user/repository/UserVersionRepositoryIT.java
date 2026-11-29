package com.example.demo.user.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.user.entity.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

class UserVersionRepositoryIT extends RepositoryIntegrationSupport {
    @Autowired UserRepository repository;

    @Test
    void persist_shouldInitializeUserVersion() {
        Long id = new UserFixtures(entityManager, transactionManager).user();
        flushAndClear();

        assertThat(repository.findById(id).orElseThrow().getVersion()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"profile", "password"})
    void saveAndFlush_shouldRejectStaleUserSnapshot(String field) {
        Long id = new UserFixtures(entityManager, transactionManager).user();
        flushAndClear();
        User stale = repository.findById(id).orElseThrow();
        Long originalVersion = stale.getVersion();
        entityManager.detach(stale);
        User current = repository.findById(id).orElseThrow();
        if (field.equals("profile")) {
            current.setDisplayName("First update");
            stale.setDisplayName("Stale update");
        } else {
            current.setPassword("first-hash");
            stale.setPassword("stale-hash");
        }
        repository.saveAndFlush(current);
        assertThat(current.getVersion()).isGreaterThan(originalVersion);
        entityManager.clear();

        assertThatThrownBy(() -> repository.saveAndFlush(stale))
            .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }
}
