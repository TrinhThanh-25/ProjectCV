package com.example.demo.user.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ControllerTestSupport;
import com.example.demo.user.dto.response.UserProfileResponse;
import com.example.demo.user.service.UserService;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(UserController.class)
class UserControllerTest extends ControllerTestSupport {

    @MockitoBean
    UserService userService;

    @Test
    void getUser_shouldReturnOkWithOnlyPublicProfileFields() throws Exception {
        when(userService.getUserProfile(1L)).thenReturn(
            UserProfileResponse.builder()
                .username("alice")
                .profileImageUrl("https://example.com/avatar.png")
                .followingCount(3L)
                .followerCount(8L)
                .rating(4.5)
                .joinedAt(LocalDateTime.of(2025, 1, 2, 10, 30))
                .build()
        );
        mvc.perform(get("/api/users/1"))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.username").value("alice"))
            .andExpect(jsonPath("$.profileImageUrl").value("https://example.com/avatar.png"))
            .andExpect(jsonPath("$.followingCount").value(3))
            .andExpect(jsonPath("$.followerCount").value(8))
            .andExpect(jsonPath("$.rating").value(4.5))
            .andExpect(jsonPath("$.joinedAt").value("2025-01-02T10:30:00"))
            .andExpect(jsonPath("$.*", hasSize(6)))
            .andExpect(jsonPath("$.password").doesNotExist())
            .andExpect(jsonPath("$.email").doesNotExist())
            .andExpect(jsonPath("$.phoneNumber").doesNotExist());

        verify(userService).getUserProfile(1L);
        verifyNoMoreInteractions(userService);
    }

    @Test
    void getUser_shouldReturnNotFound_whenUserDoesNotExist() throws Exception {
        when(userService.getUserProfile(99L)).thenThrow(
            new ResourceNotFoundException("User not found")
        );
        mvc.perform(get("/api/users/99"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.error").value("Not Found"))
            .andExpect(jsonPath("$.message").value("User not found"))
            .andExpect(jsonPath("$.path").value("/api/users/99"))
            .andExpect(jsonPath("$.timestamp").isNotEmpty())
            .andExpect(jsonPath("$.fieldErrors").isMap());
    }

    @ParameterizedTest(name = "user ID={0} → HTTP 400 without service lookup")
    @ValueSource(strings = { "abc", "9223372036854775808" })
    void getUser_shouldReturnBadRequest_whenUserIdCannotBeBoundToLong(String userId)
        throws Exception {
        mvc.perform(get("/api/users/" + userId)).andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    void getUser_shouldReturnMethodNotAllowed_whenHttpMethodIsUnsupported() throws Exception {
        mvc.perform(post("/api/users/1").with(csrf()))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(header().string("Allow", containsString("GET")));

        verifyNoInteractions(userService);
    }

    @Test
    void getUser_shouldReturnNotAcceptable_whenRequestedMediaTypeIsUnsupported() throws Exception {
        when(userService.getUserProfile(1L)).thenReturn(
            UserProfileResponse.builder().username("alice").build()
        );
        mvc.perform(get("/api/users/1").accept(MediaType.APPLICATION_XML)).andExpect(
            status().isNotAcceptable()
        );
    }
}
