package com.example.demo.media.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.config.ApiIntegrationSupport;
import org.junit.jupiter.api.Test;

class MediaControllerIT extends ApiIntegrationSupport {

    @Test
    void getMediaAsset_shouldReturnPersistedAsset() throws Exception {
        Long owner = users.user();
        Long asset = media.asset(owner);
        Long viewer = identities.user();

        mvc.perform(get("/api/media/{id}", asset).cookie(accessToken(viewer)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(asset));
    }

    @Test
    void getMediaAsset_shouldReturnNotFound_whenAssetDoesNotExist() throws Exception {
        Long user = identities.user();

        mvc.perform(get("/api/media/-1").cookie(accessToken(user))).andExpect(
            status().isNotFound()
        );
    }
}
