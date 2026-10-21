package com.example.demo.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.PermissionName;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.MediaType;

class MeControllerIT extends ApiIntegrationSupport {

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

        mvc.perform(
            withCsrf(put("/api/me"))
                .cookie(accessToken(id))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.displayName").value("Updated profile"));

        assertThat(
            jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, id)
        ).isEqualTo(request.getEmail());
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
