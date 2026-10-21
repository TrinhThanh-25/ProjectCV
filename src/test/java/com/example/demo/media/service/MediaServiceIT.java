package com.example.demo.media.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.media.dto.request.MediaAssetRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MediaServiceIT extends ServiceIntegrationSupport {

    private UserFixtures users;

    @Autowired
    MediaService service;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
    }

    @Test
    void createMediaAsset_shouldPersistOwnedAsset() {
        Long user = users.user();
        Long other = users.user();
        Long id = service.createMediaAsset(user, new MediaAssetRequest()).getId();

        assertThat(service.getMediaAsset(id).getId()).isEqualTo(id);
    }

    @Test
    void updateMediaAsset_shouldRejectForeignAsset() {
        Long user = users.user();
        Long other = users.user();
        Long id = service.createMediaAsset(user, new MediaAssetRequest()).getId();

        assertThrows(ResourceNotFoundException.class, () ->
            service.updateMediaAsset(other, id, new MediaAssetRequest())
        );
    }

    @Test
    void updateMediaAsset_shouldAcceptOwnedAsset() {
        Long user = users.user();
        Long other = users.user();
        Long id = service.createMediaAsset(user, new MediaAssetRequest()).getId();

        assertDoesNotThrow(() -> service.updateMediaAsset(user, id, new MediaAssetRequest()));
    }

    @Test
    void deleteMediaAsset_shouldRejectForeignAsset() {
        Long user = users.user();
        Long other = users.user();
        Long id = service.createMediaAsset(user, new MediaAssetRequest()).getId();

        assertThrows(ResourceNotFoundException.class, () -> service.deleteMediaAsset(other, id));
    }

    @Test
    void deleteMediaAsset_shouldRemoveOwnedAsset() {
        Long user = users.user();
        Long other = users.user();
        Long id = service.createMediaAsset(user, new MediaAssetRequest()).getId();
        service.updateMediaAsset(user, id, new MediaAssetRequest());
        service.deleteMediaAsset(user, id);

        assertThrows(ResourceNotFoundException.class, () -> service.getMediaAsset(id));
    }
}
