package com.example.demo.auth.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class RestAuthenticationEntryPointTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private final RestAuthenticationEntryPoint entryPoint = new RestAuthenticationEntryPoint(
        mapper
    );

    @Test
    void commence_shouldReturnUnauthorizedJsonWithoutSensitiveExceptionDetails() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/me/cart");
        MockHttpServletResponse response = new MockHttpServletResponse();

        entryPoint.commence(
            request,
            response,
            new BadCredentialsException("secret internal reason")
        );

        JsonNode body = mapper.readTree(response.getContentAsString());

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).startsWith("application/json");
        assertThat(body.get("status").asInt()).isEqualTo(401);
        assertThat(body.get("error").asText()).isEqualTo("Unauthorized");
        assertThat(body.get("message").asText()).isEqualTo("Authentication is required");
        assertThat(body.get("path").asText()).isEqualTo("/api/me/cart");
        assertThat(body.get("fieldErrors").isEmpty()).isTrue();
        assertThat(body.get("timestamp").asText()).isNotBlank();
        assertThat(response.getContentAsString()).doesNotContain("secret internal reason");
    }
}
