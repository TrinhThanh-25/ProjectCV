package com.trinhthanh.marketplace.platform.internal.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * Fails when the generated OpenAPI document differs from the committed {@code docs/api/openapi.yaml} (ADR-0020). Run
 * with {@code -Dopenapi.update=true} to rewrite the committed file instead.
 */
@IntegrationTest
@AutoConfigureMockMvc
class OpenApiDriftIT {

    private static final Path COMMITTED = Path.of("docs", "api", "openapi.yaml");

    private final MockMvc mvc;

    OpenApiDriftIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    @Test
    @DisplayName("The generated OpenAPI spec equals the committed docs/api/openapi.yaml")
    void committedSpecMatchesTheGeneratedOne() throws Exception {
        // given
        String generated = mvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // when
        if (Boolean.getBoolean("openapi.update")) {
            write(generated);
            return;
        }

        // then
        assertThat(COMMITTED)
                .as(
                        "%s is committed. Regenerate it with -Dit.test=OpenApiDriftIT -Dopenapi.update=true verify",
                        COMMITTED)
                .exists();
        YAMLMapper yaml = YAMLMapper.builder().build();
        JsonNode expected = yaml.readTree(Files.readString(COMMITTED, StandardCharsets.UTF_8));
        JsonNode actual = yaml.readTree(generated);
        JsonMapper json = JsonMapper.builder().build();
        assertThat(json.writerWithDefaultPrettyPrinter().writeValueAsString(actual))
                .as(
                        "The API changed. Regenerate docs/api/openapi.yaml: -Dit.test=OpenApiDriftIT -Dopenapi.update=true verify")
                .isEqualTo(json.writerWithDefaultPrettyPrinter().writeValueAsString(expected));
    }

    @Test
    @DisplayName("The spec is deterministic, lists the API paths, and publishes the error code catalog")
    void specShape() throws Exception {
        // given
        String generated = mvc.perform(get("/v3/api-docs.yaml"))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // when
        JsonNode spec = YAMLMapper.builder().build().readTree(generated);

        // then
        assertThat(spec.path("info").path("version").asString()).isEqualTo("v1");
        assertThat(spec.path("servers")).hasSize(1);
        assertThat(spec.path("servers").get(0).path("url").asString()).isEqualTo("/");
        assertThat(spec.path("paths").propertyNames()).contains("/api/v1/auth/login", "/api/v1/me/sessions");
        JsonNode codes = spec.path("components")
                .path("schemas")
                .path("ProblemDetails")
                .path("properties")
                .path("code")
                .path("enum");
        assertThat(codes).isNotEmpty();
        assertThat(codes.valueStream().map(JsonNode::asString))
                .contains(
                        "VALIDATION_FAILED",
                        "PAYLOAD_TOO_LARGE",
                        "NOT_ACCEPTABLE",
                        "INTERNAL_ERROR",
                        "IDENTITY_EMAIL_TAKEN",
                        "IDENTITY_LOGIN_LOCKED")
                .isSorted();
    }

    private static void write(String generated) throws IOException {
        Files.createDirectories(COMMITTED.getParent());
        Files.writeString(COMMITTED, generated.replace("\r\n", "\n"), StandardCharsets.UTF_8);
    }
}
