package com.example.demo.media.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.media.dto.request.MediaAssetRequest;
import com.example.demo.user.enums.PermissionName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class MyMediaControllerIT extends ApiIntegrationSupport {

    @Test
    void createMediaAsset_shouldCommitAssetOwnedByAuthenticatedUser() throws Exception {
        Long user = identities.user(PermissionName.MEDIA_MANAGE);

        mvc.perform(
            withCsrf(post("/api/me/media"))
                .cookie(accessToken(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new MediaAssetRequest()))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").isNumber());

        assertThat(jdbc.queryForObject("SELECT user_id FROM media_assets", Long.class)).isEqualTo(
            user
        );
    }

    @Test
    void updateMediaAsset_shouldRetainOwnershipOfPersistedAsset() throws Exception {
        Long user = identities.user(PermissionName.MEDIA_MANAGE);
        Long asset = media.asset(user);

        mvc.perform(
            withCsrf(put("/api/me/media/{id}", asset))
                .cookie(accessToken(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new MediaAssetRequest()))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(asset));

        assertThat(
            jdbc.queryForObject("SELECT user_id FROM media_assets WHERE id=?", Long.class, asset)
        ).isEqualTo(user);
    }

    @Test
    void deleteMediaAsset_shouldCommitRemoval() throws Exception {
        Long user = identities.user(PermissionName.MEDIA_MANAGE);
        Long asset = media.asset(user);

        mvc.perform(
            withCsrf(delete("/api/me/media/{id}", asset)).cookie(accessToken(user))
        ).andExpect(status().isNoContent());

        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM media_assets WHERE id=?",
                Integer.class,
                asset
            )
        ).isZero();
    }

    @ParameterizedTest(name = "{0} foreign asset")
    @ValueSource(strings = { "PUT", "DELETE" })
    void mediaEndpoint_shouldReturnNotFoundAndPreserveAsset_whenCallerIsNotOwner(String method)
        throws Exception {
        Long owner = users.user();
        Long asset = media.asset(owner);
        Long user = identities.user(PermissionName.MEDIA_MANAGE);

        mvc.perform(
            withCsrf(request(HttpMethod.valueOf(method), "/api/me/media/{id}", asset))
                .cookie(accessToken(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new MediaAssetRequest()))
        ).andExpect(status().isNotFound());

        assertThat(
            jdbc.queryForObject("SELECT user_id FROM media_assets WHERE id=?", Long.class, asset)
        ).isEqualTo(owner);
    }

    @Test
    void createMediaAsset_shouldReturnForbiddenWithoutWriting_whenPermissionIsMissing()
        throws Exception {
        Long user = identities.user();

        mvc.perform(
            withCsrf(post("/api/me/media"))
                .cookie(accessToken(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new MediaAssetRequest()))
        ).andExpect(status().isForbidden());

        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM media_assets", Integer.class)
        ).isZero();
    }
}
