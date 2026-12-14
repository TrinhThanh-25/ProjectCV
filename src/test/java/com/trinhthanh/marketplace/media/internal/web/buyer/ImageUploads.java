package com.trinhthanh.marketplace.media.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** The client side of an upload, through the real API and a real PUT to MinIO: slot, PUT, Confirm. */
public final class ImageUploads {

    static final HttpClient HTTP = HttpClient.newHttpClient();

    /** A slot the API issued: the Image ID and the raw JSON body. */
    public record Slot(UUID imageId, String json) {}

    private final MockMvc mvc;

    public ImageUploads(MockMvc mvc) {
        this.mvc = mvc;
    }

    /** Requests a slot for a file of {@code sizeBytes} declared as {@code contentType}. */
    public Slot requestSlot(Tokens tokens, String contentType, int sizeBytes) throws Exception {
        String json = mvc.perform(post("/api/v1/me/images")
                        .header(HttpHeaders.AUTHORIZATION, tokens.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"contentType":"%s","sizeBytes":%d}""".formatted(contentType, sizeBytes)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return new Slot(UUID.fromString(JsonPath.read(json, "$.imageId")), json);
    }

    /** PUTs {@code file} to the slot's presigned URL with the slot's required headers, and expects MinIO to take it. */
    public static void put(Slot slot, byte[] file) throws Exception {
        HttpRequest.Builder put = HttpRequest.newBuilder(URI.create(JsonPath.read(slot.json(), "$.uploadUrl")))
                .timeout(Duration.ofSeconds(30))
                .PUT(BodyPublishers.ofByteArray(file));
        Map<String, String> headers = JsonPath.read(slot.json(), "$.requiredHeaders");
        headers.forEach((name, value) -> {
            // The HTTP client sets Content-Length itself, from the body.
            if (!name.equalsIgnoreCase("Content-Length")) {
                put.header(name, value);
            }
        });
        assertThat(HTTP.send(put.build(), BodyHandlers.ofString()).statusCode()).isEqualTo(200);
    }

    /** Requests a slot that declares {@code file}'s exact size, PUTs the file to it and returns the Image ID. */
    public UUID upload(Tokens tokens, String contentType, byte[] file) throws Exception {
        Slot slot = requestSlot(tokens, contentType, file.length);
        put(slot, file);
        return slot.imageId();
    }

    public ResultActions confirm(Tokens tokens, UUID id) throws Exception {
        return mvc.perform(
                post("/api/v1/me/images/" + id + "/confirm").header(HttpHeaders.AUTHORIZATION, tokens.bearer()));
    }

    static HttpResponse<byte[]> get(String url) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), BodyHandlers.ofByteArray());
    }
}
