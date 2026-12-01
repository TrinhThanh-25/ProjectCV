package com.trinhthanh.marketplace.media.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MinioClient;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Requesting an upload slot and uploading to it (media-upload issue 02, stories 1, 2, 6 and 16). */
@IntegrationTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class UploadSlotIT {

    private static final int MAX_BYTES = 5_242_880;
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private final MockMvc mvc;

    UploadSlotIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    private static String json(String contentType, long sizeBytes) {
        return """
                {"contentType":"%s","sizeBytes":%d}""".formatted(contentType, sizeBytes);
    }

    private static MockHttpServletRequestBuilder slot(Tokens tokens, String body) {
        return post("/api/v1/me/images")
                .header(HttpHeaders.AUTHORIZATION, tokens.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private MockHttpServletResponse requestSlot(Tokens tokens, String contentType, int sizeBytes) throws Exception {
        return mvc.perform(slot(tokens, json(contentType, sizeBytes)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse();
    }

    /** PUTs {@code body} to the slot's URL with the slot's own headers, except those {@code overrides} replace. */
    private static HttpResponse<String> put(MockHttpServletResponse slot, byte[] body, Map<String, String> overrides)
            throws Exception {
        String json = slot.getContentAsString();
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(JsonPath.read(json, "$.uploadUrl")))
                .timeout(Duration.ofSeconds(30))
                .PUT(BodyPublishers.ofByteArray(body));
        Map<String, String> headers = JsonPath.read(json, "$.requiredHeaders");
        headers.forEach((name, value) -> {
            // The HTTP client sets Content-Length from the body itself and refuses to take it as a header.
            if (!name.equalsIgnoreCase("Content-Length")) {
                request.header(name, overrides.getOrDefault(name, value));
            }
        });
        return HTTP.send(request.build(), BodyHandlers.ofString());
    }

    private static String imageId(MockHttpServletResponse slot) {
        try {
            return JsonPath.read(slot.getContentAsString(), "$.imageId");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    @DisplayName("a slot request returns 201 with no Location, a presigned URL, the exact headers and an expiry")
    void slotRequestAnswersWithTheUploadDetails() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);

        // when
        MockHttpServletResponse response = requestSlot(tokens, "image/png", 1234);
        String id = imageId(response);

        // then
        // no GET exists for an Image, so a Location would point at a 404 (api.md#methods-and-status-codes)
        assertThat(response.getHeader(HttpHeaders.LOCATION)).isNull();
        String body = response.getContentAsString();
        assertThat((String) JsonPath.read(body, "$.uploadUrl"))
                .contains("/pending/")
                .contains("/" + id + "?")
                .contains("X-Amz-Signature");
        assertThat(JsonPath.<Map<String, String>>read(body, "$.requiredHeaders"))
                .containsEntry("Content-Type", "image/png")
                .containsEntry("Content-Length", "1234");
        assertThat((String) JsonPath.read(body, "$.expiresAt"))
                .isEqualTo(TestInfrastructure.NOW.plus(Duration.ofMinutes(15)).toString());
    }

    @Test
    @DisplayName("a PUT with the returned headers lands under pending/")
    void putWithTheReturnedHeadersLandsInStorage() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        MockHttpServletResponse response = requestSlot(tokens, "image/png", 64);

        // when
        HttpResponse<String> uploaded = put(response, new byte[64], Map.of());

        // then
        assertThat(uploaded.statusCode()).isEqualTo(200);
        assertThat(MinioClient.keys("pending/")).anyMatch(key -> key.endsWith("/" + imageId(response)));
    }

    @Test
    @DisplayName("a PUT with a different Content-Length is refused by storage")
    void putWithAnotherLengthIsRefused() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        MockHttpServletResponse response = requestSlot(tokens, "image/png", 64);

        // when
        HttpResponse<String> uploaded = put(response, new byte[65], Map.of());

        // then
        assertThat(uploaded.statusCode()).isEqualTo(403);
        assertThat(MinioClient.keys("pending/")).noneMatch(key -> key.endsWith("/" + imageId(response)));
    }

    @Test
    @DisplayName("a PUT with a different Content-Type is refused by storage")
    void putWithAnotherTypeIsRefused() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        MockHttpServletResponse response = requestSlot(tokens, "image/png", 64);

        // when
        HttpResponse<String> uploaded = put(response, new byte[64], Map.of("Content-Type", "text/html"));

        // then
        assertThat(uploaded.statusCode()).isEqualTo(403);
        assertThat(MinioClient.keys("pending/")).noneMatch(key -> key.endsWith("/" + imageId(response)));
    }

    @Test
    @DisplayName("an anonymous GET on a pending/ object is refused")
    void pendingObjectsAreNotPubliclyReadable() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        MockHttpServletResponse response = requestSlot(tokens, "image/png", 64);
        put(response, new byte[64], Map.of());
        String key = MinioClient.keys("pending/").stream()
                .filter(k -> k.endsWith("/" + imageId(response)))
                .findFirst()
                .orElseThrow();

        // when
        HttpResponse<String> read = HTTP.send(
                HttpRequest.newBuilder(URI.create(MinioClient.objectUrl(key)))
                        .GET()
                        .build(),
                BodyHandlers.ofString());

        // then
        assertThat(read.statusCode()).isEqualTo(403);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("validRequests")
    @DisplayName("each accepted type and the upper size bound pass")
    void validRequestsPass(String body) throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);

        // when / then
        mvc.perform(slot(tokens, body)).andExpect(status().isCreated());
    }

    static Stream<Arguments> validRequests() {
        return Stream.of(
                Arguments.of(json("image/jpeg", 1)),
                Arguments.of(json("image/png", 1000)),
                Arguments.of(json("image/webp", MAX_BYTES)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidRequests")
    @DisplayName("an invalid slot request is 400 VALIDATION_FAILED")
    void invalidRequestsAreRefused(String body) throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);

        // when / then
        mvc.perform(slot(tokens, body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    static Stream<Arguments> invalidRequests() {
        return Stream.of(
                Arguments.of(json("image/png", MAX_BYTES + 1)),
                Arguments.of(json("image/png", 0)),
                Arguments.of(json("image/png", -5)),
                Arguments.of(json("image/png", 3_000_000_000L)),
                Arguments.of(json("image/png", Long.MAX_VALUE)),
                Arguments.of(json("image/gif", 100)),
                Arguments.of(json("text/plain", 100)),
                Arguments.of("""
                        {"sizeBytes":100}"""),
                Arguments.of("""
                        {"contentType":"image/png"}"""));
    }

    @Test
    @DisplayName("a size that is not a number is 400 MALFORMED_REQUEST")
    void nonNumericSizeIsMalformed() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);

        // when / then
        mvc.perform(slot(tokens, """
                        {"contentType":"image/png","sizeBytes":"abc"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    @DisplayName("a slot request without authentication is 401")
    void unauthenticatedIsRefused() throws Exception {
        // when / then
        mvc.perform(post("/api/v1/me/images")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("image/png", 100)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists(HttpHeaders.WWW_AUTHENTICATE));
    }

    @Test
    @DisplayName("a slot request logs no presigned URL and no signature")
    void slotRequestLogsNoPresignedUrl(CapturedOutput output) throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);

        // when
        MockHttpServletResponse response = requestSlot(tokens, "image/png", 64);

        String url = JsonPath.read(response.getContentAsString(), "$.uploadUrl");

        // then
        assertThat(output.getAll()).doesNotContain("X-Amz-Signature").doesNotContain(url);
    }
}
