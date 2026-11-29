package com.trinhthanh.marketplace.platform.internal.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

/** Actuator runs on its own port. The API's deny-by-default chain must not take the health gate down with it. */
@IntegrationTest
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ManagementEndpointsIT {

    private final Environment environment;
    private final HttpClient client = HttpClient.newHttpClient();

    ManagementEndpointsIT(Environment environment) {
        this.environment = environment;
    }

    private HttpResponse<String> get(String portProperty, String path) throws IOException, InterruptedException {
        String port = environment.getRequiredProperty(portProperty);
        return client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    @DisplayName("Health and its probes are open on the management port")
    void healthIsOpen() throws Exception {
        // when / then
        assertThat(get("local.management.port", "/actuator/health").statusCode())
                .isEqualTo(200);
        assertThat(get("local.management.port", "/actuator/health/liveness").statusCode())
                .isEqualTo(200);
        assertThat(get("local.management.port", "/actuator/health/readiness").statusCode())
                .isEqualTo(200);
        assertThat(get("local.management.port", "/actuator/info").statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("Every other actuator path is denied on the management port")
    void everythingElseIsDenied() throws Exception {
        // when / then
        assertThat(get("local.management.port", "/actuator/env").statusCode()).isIn(401, 403);
        assertThat(get("local.management.port", "/actuator/prometheus").statusCode())
                .isIn(401, 403);
        assertThat(get("local.management.port", "/actuator").statusCode()).isIn(401, 403);
    }

    @Test
    @DisplayName("A denied actuator request is Problem Details with a code, on both ports")
    void denialsCarryACode() throws Exception {
        // when
        HttpResponse<String> onManagementPort = get("local.management.port", "/actuator/env");
        HttpResponse<String> onApiPort = get("local.server.port", "/actuator/env");

        // then
        for (HttpResponse<String> response : java.util.List.of(onManagementPort, onApiPort)) {
            assertThat(response.headers().firstValue("Content-Type"))
                    .hasValueSatisfying(type -> assertThat(type).startsWith("application/problem+json"));
            assertThat(response.body()).contains("\"code\":\"AUTHENTICATION_REQUIRED\"");
        }
    }

    @Test
    @DisplayName("Actuator is not served on the API port")
    void notOnTheApiPort() throws Exception {
        // when
        HttpResponse<String> response = get("local.server.port", "/actuator/health");

        // then
        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).contains("\"code\":\"NOT_FOUND\"");
    }
}
