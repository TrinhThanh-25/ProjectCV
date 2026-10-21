package com.example.demo.media.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.media.MediaFixtures;
import com.example.demo.fixture.user.UserFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MediaAssetRepositoryIT extends RepositoryIntegrationSupport {

    private MediaFixtures media;

    private UserFixtures users;

    @Autowired
    MediaAssetRepository repository;

    @BeforeEach
    void setUpFixtures() {
        media = new MediaFixtures(entityManager, transactionManager);
        users = new UserFixtures(entityManager, transactionManager);
    }

    @Test
    void findByUserIdAndId_shouldExcludeForeignAsset() {
        Long owner = users.user();
        Long id = media.asset(owner);

        assertThat(repository.findByUserIdAndId(-1L, id).isEmpty()).isTrue();
    }

    @Test
    void findByUserIdAndId_shouldReturnOwnedAsset() {
        Long owner = users.user();
        Long id = media.asset(owner);

        assertThat(repository.findByUserIdAndId(owner, id).orElseThrow().getId()).isEqualTo(id);
    }
}
