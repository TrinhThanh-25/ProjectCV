package com.example.demo.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.media.ImageUploadFixtures;
import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.PermissionName;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

class MeControllerIT extends ApiIntegrationSupport {

    @ParameterizedTest(name = "preserve stored details for payload {0}")
    @ValueSource(strings = { "{}", "{\"displayName\":null,\"phoneNumber\":null,\"gender\":null,\"dateOfBirth\":null}" })
    void updateCurrentUser_shouldPreserveStoredFields_whenOmittedOrOptionalDetailsAreNull(String json) throws Exception {
        Long userId = identities.user(PermissionName.PROFILE_MANAGE);
        Long imageId = new ImageUploadFixtures(entityManager, transactionManager).image(userId);
        UserRequest initial = request();
        initial.setPhoneNumber("0901234567");
        initial.setProfileImageId(imageId);
        mvc.perform(withCsrf(put("/api/me")).cookie(accessToken(userId))
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(initial)))
            .andExpect(status().isOk());

        mvc.perform(withCsrf(put("/api/me")).cookie(accessToken(userId))
            .contentType(MediaType.APPLICATION_JSON).content(json))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value(initial.getUsername()))
            .andExpect(jsonPath("$.email").value(initial.getEmail()))
            .andExpect(jsonPath("$.displayName").value(initial.getDisplayName()))
            .andExpect(jsonPath("$.phoneNumber").value(initial.getPhoneNumber()))
            .andExpect(jsonPath("$.profileImageId").value(imageId));

        assertThat(jdbc.queryForObject("SELECT profile_image_id FROM users WHERE id=?", Long.class, userId))
            .isEqualTo(imageId);
    }

    @Test
    void updateCurrentUser_shouldRemoveAvatarReference_whenAvatarIsExplicitlyNull() throws Exception {
        Long userId = identities.user(PermissionName.PROFILE_MANAGE);
        Long imageId = new ImageUploadFixtures(entityManager, transactionManager).image(userId);
        jdbc.update("UPDATE users SET profile_image_id=? WHERE id=?", imageId, userId);

        mvc.perform(withCsrf(put("/api/me")).cookie(accessToken(userId))
                .contentType(MediaType.APPLICATION_JSON).content("{\"profileImageId\":null}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.profileImageId").isEmpty());

        assertThat(jdbc.queryForObject("SELECT profile_image_id FROM users WHERE id=?", Long.class, userId))
            .isNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM image_upload WHERE id=?", Long.class, imageId))
            .isEqualTo(1L);
    }

    @ParameterizedTest(name = "explicit null identity field={0} → rejected")
    @ValueSource(strings = { "username", "email" })
    void updateCurrentUser_shouldRejectNullIdentityWithoutWriting(String field) throws Exception {
        Long userId = identities.user(PermissionName.PROFILE_MANAGE);
        String original = jdbc.queryForObject("SELECT username FROM users WHERE id=?", String.class, userId);

        mvc.perform(withCsrf(put("/api/me")).cookie(accessToken(userId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"displayName\":\"Rejected change\",\"" + field + "\":null}"))
            .andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("SELECT username FROM users WHERE id=?", String.class, userId))
            .isEqualTo(original);
        assertThat(jdbc.queryForObject("SELECT display_name FROM users WHERE id=?", String.class, userId))
            .isNull();
    }

    @Test
    void getCurrentUser_shouldUseIdentityFromSignedCookie() throws Exception {
        Long id = identities.user(PermissionName.PROFILE_MANAGE);

        mvc.perform(get("/api/me").cookie(accessToken(id)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void updateCurrentUser_shouldCommitBoundRequest() throws Exception {
        Long id = identities.user(PermissionName.PROFILE_MANAGE);
        UserRequest request = request();
        Long imageId = new ImageUploadFixtures(entityManager, transactionManager).image(id);
        request.setProfileImageId(imageId);

        mvc.perform(
            withCsrf(put("/api/me"))
                .cookie(accessToken(id))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.displayName").value("Updated profile"))
            .andExpect(jsonPath("$.profileImageId").value(imageId));

        assertThat(
            jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, id)
        ).isEqualTo(request.getEmail());
        assertThat(jdbc.queryForObject("SELECT profile_image_id FROM users WHERE id=?", Long.class, id))
            .isEqualTo(imageId);
    }

    @Test
    void updateCurrentUser_shouldRollbackProfile_whenImageDoesNotExist() throws Exception {
        Long id = identities.user(PermissionName.PROFILE_MANAGE);
        String original = jdbc.queryForObject("SELECT username FROM users WHERE id=?", String.class, id);
        UserRequest request = request();
        request.setProfileImageId(Long.MAX_VALUE);

        mvc.perform(withCsrf(put("/api/me"))
                .cookie(accessToken(id))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("SELECT username FROM users WHERE id=?", String.class, id))
            .isEqualTo(original);
    }

    @Test
    void updateCurrentUser_shouldPreserveProfile_whenEmailIsDuplicated() throws Exception {
        Long other = users.user();
        Long id = identities.user(PermissionName.PROFILE_MANAGE);
        String original = jdbc.queryForObject(
            "SELECT username FROM users WHERE id=?",
            String.class,
            id
        );
        UserRequest request = request();
        request.setEmail(
            jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, other)
        );

        mvc.perform(
            withCsrf(put("/api/me"))
                .cookie(accessToken(id))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isConflict());

        assertThat(
            jdbc.queryForObject("SELECT username FROM users WHERE id=?", String.class, id)
        ).isEqualTo(original);
    }

    @Test
    void updateCurrentUser_shouldReturnBadRequestWithoutWriting_whenEmailIsInvalid()
        throws Exception {
        Long id = identities.user(PermissionName.PROFILE_MANAGE);
        UserRequest request = request();
        request.setEmail("invalid-email");

        mvc.perform(
            withCsrf(put("/api/me"))
                .cookie(accessToken(id))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isBadRequest());

        assertThat(
            jdbc.queryForObject("SELECT display_name FROM users WHERE id=?", String.class, id)
        ).isNull();
    }

    @Test
    void getCurrentUserRoles_shouldIncludePersistedPermissions() throws Exception {
        Long id = identities.user(PermissionName.PROFILE_MANAGE);

        mvc.perform(get("/api/me/roles").cookie(accessToken(id)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].roleName").value("USER"))
            .andExpect(jsonPath("$[0].permissions[0].permissionName").value("PROFILE_MANAGE"));
    }

    @Test
    void getCurrentUser_shouldReturnForbidden_whenPermissionHasBeenRevokedAfterTokenIssuance()
        throws Exception {
        Long id = identities.user(PermissionName.PROFILE_MANAGE);
        Cookie token = accessToken(id);
        jdbc.update("DELETE FROM role_permissions");

        mvc.perform(get("/api/me").cookie(token)).andExpect(status().isForbidden());
    }

    @Test
    void updateCurrentUser_shouldReturnForbidden_whenCsrfIsMissing() throws Exception {
        Long id = identities.user(PermissionName.PROFILE_MANAGE);

        mvc.perform(
            put("/api/me")
                .cookie(accessToken(id))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request()))
        ).andExpect(status().isForbidden());
    }

    @ParameterizedTest(name = "account status={0}")
    @EnumSource(value = AccountStatus.class, names = { "INACTIVE", "SUSPENDED", "BANNED" })
    void getCurrentUser_shouldReturnUnauthorized_whenAccountIsDisabledAfterTokenIssuance(
        AccountStatus accountStatus
    ) throws Exception {
        Long id = identities.user(PermissionName.PROFILE_MANAGE);
        Cookie token = accessToken(id);
        jdbc.update("UPDATE users SET account_status=? WHERE id=?", accountStatus.name(), id);

        mvc.perform(get("/api/me").cookie(token)).andExpect(status().isUnauthorized());
    }

    private UserRequest request() {
        UserRequest request = new UserRequest();
        request.setUsername("updated-user");
        request.setEmail("updated@example.test");
        request.setDisplayName("Updated profile");
        return request;
    }
}
