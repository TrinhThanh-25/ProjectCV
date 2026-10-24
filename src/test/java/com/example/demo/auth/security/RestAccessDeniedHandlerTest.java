package com.example.demo.auth.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class RestAccessDeniedHandlerTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private final RestAccessDeniedHandler handler = new RestAccessDeniedHandler(mapper);

    @Test
    void handle_shouldReturnForbiddenJsonWithoutSensitiveExceptionDetails() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/me/cart/items");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.handle(request, response, new AccessDeniedException("internal permission detail"));

        JsonNode body = mapper.readTree(response.getContentAsString());

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).startsWith("application/json");
        assertThat(body.get("status").asInt()).isEqualTo(403);
        assertThat(body.get("error").asText()).isEqualTo("Forbidden");
        assertThat(body.get("message").asText()).isEqualTo("Access denied");
        assertThat(body.get("path").asText()).isEqualTo("/api/me/cart/items");
        assertThat(body.get("fieldErrors").isEmpty()).isTrue();
        assertThat(body.get("timestamp").asText()).isNotBlank();
        assertThat(response.getContentAsString()).doesNotContain("internal permission detail");
    }
}
