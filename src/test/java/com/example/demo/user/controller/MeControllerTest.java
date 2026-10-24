package com.example.demo.user.controller;

import static com.example.demo.testdata.user.UserTestData.userRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ControllerTestSupport;
import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.enums.RoleName;
import com.example.demo.user.service.UserService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(MeController.class)
class MeControllerTest extends ControllerTestSupport {

    @MockitoBean
    UserService userService;

    @Test
    void getCurrentUser_shouldReturnOkWithAuthenticatedUser() throws Exception {
        UserResponse response = new UserResponse();
        response.setUsername("alice");
        when(userService.getUser(1L)).thenReturn(response);
        mvc.perform(get("/api/me"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("alice"));
    }

    @Test
    void getCurrentUser_shouldReturnForbidden_whenProfilePermissionIsMissing() throws Exception {
        mvc.perform(get("/api/me").with(jwt().authorities()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(userService);
    }

    @Test
    void updateCurrentUser_shouldReturnOkWithUpdatedAuthenticatedUser() throws Exception {
        UserRequest request = userRequest();
        request.setProfileImageId(20L);
        UserResponse response = new UserResponse();
        response.setUsername("alice");
        response.setEmail("alice@example.com");
        response.setProfileImageId(20L);
        when(userService.updateUser(eq(1L), any(UserRequest.class))).thenReturn(response);
        mvc.perform(
            put("/api/me")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("alice"))
            .andExpect(jsonPath("$.email").value("alice@example.com"))
            .andExpect(jsonPath("$.profileImageId").value(20L));
        ArgumentCaptor<UserRequest> captor = ArgumentCaptor.forClass(UserRequest.class);

        verify(userService).updateUser(eq(1L), captor.capture());

        assertThat(captor.getValue().getUsername()).isEqualTo("alice");
        assertThat(captor.getValue().getEmail()).isEqualTo("alice@example.com");
        assertThat(captor.getValue().getProfileImageId()).isEqualTo(20L);
    }

    @ParameterizedTest(name = "username=[{0}], email=[{1}] → HTTP 400")
    @CsvSource({ "'', bad", "'', alice@example.com", "alice, bad" })
    void updateCurrentUser_shouldReturnBadRequest_whenProfileFieldsAreInvalid(
        String username,
        String email
    ) throws Exception {
        UserRequest request = userRequest();
        request.setUsername(username);
        request.setEmail(email);
        mvc.perform(
            put("/api/me")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    void updateCurrentUser_shouldReturnForbidden_whenCsrfTokenIsMissing() throws Exception {
        UserRequest request = userRequest();

        mvc.perform(
            put("/api/me")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(userService);
    }

    @Test
    void getCurrentUserRoles_shouldReturnOkWithUserRoles() throws Exception {
        RoleResponse response = new RoleResponse();
        response.setRoleName(RoleName.USER);
        when(userService.getUserRoles(1L)).thenReturn(List.of(response));
        mvc.perform(get("/api/me/roles"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].roleName").value("USER"));

        verify(userService).getUserRoles(1L);
    }
}
