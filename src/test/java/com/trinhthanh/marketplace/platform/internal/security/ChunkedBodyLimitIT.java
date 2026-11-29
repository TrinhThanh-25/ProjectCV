package com.trinhthanh.marketplace.platform.internal.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.ProbeController;
import com.trinhthanh.marketplace.testsupport.TestJwt;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;

/** A real HTTP client over a real socket: only a chunked request has no Content-Length to check up front. */
@IntegrationTest
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(ProbeController.class)
class ChunkedBodyLimitIT {

    private static final int LIMIT = 1024 * 1024;

    private final Environment environment;
    private final HttpClient client = HttpClient.newHttpClient();

    ChunkedBodyLimitIT(Environment environment) {
        this.environment = environment;
    }

    private HttpResponse<String> postChunked(byte[] body) throws IOException, InterruptedException {
        String port = environment.getRequiredProperty("local.server.port");
        // ofInputStream has no known length, so the client sends Transfer-Encoding: chunked.
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/me/named"))
                .header("Authorization", "Bearer " + TestJwt.token().build())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(body)))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    @DisplayName("A chunked body that grows past the limit is 413 PAYLOAD_TOO_LARGE Problem Details")
    void chunkedBodyOverTheLimit() throws Exception {
        // given a JSON document that is valid up to the point the limit cuts it off
        byte[] body = ("{\"name\":\"" + "a".repeat(LIMIT + 10) + "\",\"rating\":3}").getBytes(StandardCharsets.UTF_8);

        // when
        HttpResponse<String> response = postChunked(body);

        // then
        assertThat(response.statusCode()).isEqualTo(413);
        assertThat(response.headers().firstValue("Content-Type"))
                .hasValueSatisfying(type -> assertThat(type).startsWith("application/problem+json"));
        assertThat(response.body()).contains("\"code\":\"PAYLOAD_TOO_LARGE\"").contains("\"type\":\"about:blank\"");
    }

    @Test
    @DisplayName("A chunked body within the limit is read normally")
    void chunkedBodyWithinTheLimit() throws Exception {
        // when
        HttpResponse<String> response = postChunked("{\"name\":\"ok\",\"rating\":3}".getBytes(StandardCharsets.UTF_8));

        // then
        assertThat(response.statusCode()).isEqualTo(200);
    }
}
