package com.example.demo.config;

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** A separate cookie jar per simulated browser, using the real HTTP and CSRF endpoints. */
public final class FlowHttpClient implements AutoCloseable {

    private final URI baseUri;
    private final ObjectMapper objectMapper;
    private final HttpClient client;

    public FlowHttpClient(URI baseUri, ObjectMapper objectMapper) {
        this.baseUri = baseUri;
        this.objectMapper = objectMapper;
        this.client = HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    }

    public HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return send("GET", path, null, false);
    }

    public HttpResponse<String> post(String path, Object body)
        throws IOException, InterruptedException {
        return send("POST", path, body, true);
    }

    public HttpResponse<String> put(String path, Object body)
        throws IOException, InterruptedException {
        return send("PUT", path, body, true);
    }

    /** Explicit client command identity; no automatic key generation or retry. */
    public HttpResponse<String> post(String path, Object body, String idempotencyKey)
        throws IOException, InterruptedException {
        return send("POST", path, body, true, idempotencyKey);
    }

    public HttpResponse<String> put(String path, Object body, String idempotencyKey)
        throws IOException, InterruptedException {
        return send("PUT", path, body, true, idempotencyKey);
    }

    public HttpResponse<String> delete(String path) throws IOException, InterruptedException {
        return send("DELETE", path, null, true);
    }

    public HttpResponse<String> send(String method, String path, Object body, boolean includeCsrf)
        throws IOException, InterruptedException {
        return send(method, path, body, includeCsrf, null);
    }

    public HttpResponse<String> send(String method, String path, Object body, boolean includeCsrf,
        String idempotencyKey) throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(baseUri.resolve(path))
            .timeout(Duration.ofSeconds(20))
            .header("Accept", "application/json");
        if (idempotencyKey != null) {
            request.header("Idempotency-Key", idempotencyKey);
        }
        if (includeCsrf) {
            HttpResponse<String> csrf = get("/api/csrf");
            if (csrf.statusCode() != 200) {
                throw new IllegalStateException(
                    "Cannot obtain CSRF token: " + csrf.statusCode() + " " + csrf.body()
                );
            }
            JsonNode token = objectMapper.readTree(csrf.body());
            request.header(token.get("headerName").asText(), token.get("token").asText());
        }
        HttpRequest.BodyPublisher publisher = HttpRequest.BodyPublishers.noBody();
        if (body != null) {
            request.header("Content-Type", "application/json");
            publisher = HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body));
        }
        return client.send(
            request.method(method, publisher).build(),
            HttpResponse.BodyHandlers.ofString()
        );
    }

    @Override
    public void close() {
        client.close();
    }
}
