package com.trinhthanh.marketplace.media.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.media.internal.integration.ImageFixtures;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MinioClient;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** Confirming an uploaded Image and reading its public URLs (media-upload issue 03, stories 3, 4, 5, 12 and 16). */
@IntegrationTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class ConfirmImageIT {

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private final MockMvc mvc;
    private final ImageUrls imageUrls;

    ConfirmImageIT(MockMvc mvc, ImageUrls imageUrls) {
        this.mvc = mvc;
        this.imageUrls = imageUrls;
    }

    /** Requests a slot, PUTs {@code file} to it and returns the Image ID. */
    private UUID upload(Tokens tokens, String contentType, byte[] file) throws Exception {
        MockHttpServletResponse slot = mvc.perform(post("/api/v1/me/images")
                        .header(HttpHeaders.AUTHORIZATION, tokens.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"contentType":"%s","sizeBytes":%d}""".formatted(contentType, file.length)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse();
        String json = slot.getContentAsString();
        HttpRequest.Builder put = HttpRequest.newBuilder(URI.create(JsonPath.read(json, "$.uploadUrl")))
                .timeout(Duration.ofSeconds(30))
                .PUT(BodyPublishers.ofByteArray(file));
        Map<String, String> headers = JsonPath.read(json, "$.requiredHeaders");
        headers.forEach((name, value) -> {
            if (!name.equalsIgnoreCase("Content-Length")) {
                put.header(name, value);
            }
        });
        assertThat(HTTP.send(put.build(), BodyHandlers.ofString()).statusCode()).isEqualTo(200);
        return UUID.fromString(JsonPath.read(json, "$.imageId"));
    }

    private MockHttpServletResponse confirm(Tokens tokens, UUID id) throws Exception {
        return mvc.perform(
                        post("/api/v1/me/images/" + id + "/confirm").header(HttpHeaders.AUTHORIZATION, tokens.bearer()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
    }

    private static HttpResponse<byte[]> get(String url) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), BodyHandlers.ofByteArray());
    }

    private static int[] sizeOfJpeg(byte[] jpeg) throws IOException {
        var image = ImageIO.read(new ByteArrayInputStream(jpeg));
        return new int[] {image.getWidth(), image.getHeight()};
    }

    @Test
    @DisplayName("Confirm returns the three public URLs, and each serves a WebP within its size bound")
    void confirmServesEveryUrl() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = upload(tokens, "image/jpeg", ImageFixtures.jpeg(3000, 2000));

        // when
        String body = confirm(tokens, id).getContentAsString();

        // then
        assertThat((String) JsonPath.read(body, "$.id")).isEqualTo(id.toString());
        var expected = imageUrls.of(id).urls();
        assertThat((String) JsonPath.read(body, "$.urls.full")).isEqualTo(expected.full());
        assertThat((String) JsonPath.read(body, "$.urls.md")).isEqualTo(expected.md());
        assertThat((String) JsonPath.read(body, "$.urls.sm")).isEqualTo(expected.sm());
        Map<String, Integer> bounds = Map.of("full", 2048, "md", 800, "sm", 320);
        for (var entry : bounds.entrySet()) {
            HttpResponse<byte[]> served = get(JsonPath.read(body, "$.urls." + entry.getKey()));
            assertThat(served.statusCode()).isEqualTo(200);
            ImageFixtures.Webp webp = ImageFixtures.Webp.read(served.body());
            assertThat(webp.longEdge()).isEqualTo(entry.getValue());
            assertThat(webp.carriesMetadata()).isFalse();
        }
    }

    @Test
    @DisplayName(
            "a photo with EXIF orientation 6 and GPS tags comes back portrait with no EXIF, and nothing stays pending")
    void rotatesAndStripsMetadata() throws Exception {
        // given a landscape JPEG that says "rotate me"
        Tokens tokens = AuthSupport.registerMobile(mvc);
        byte[] photo = ImageFixtures.jpegWithExif(600, 400, 6);
        assertThat(sizeOfJpeg(photo)).containsExactly(600, 400);
        UUID id = upload(tokens, "image/jpeg", photo);

        // when
        String body = confirm(tokens, id).getContentAsString();

        // then
        ImageFixtures.Webp full = ImageFixtures.Webp.read(
                get(JsonPath.<String>read(body, "$.urls.full")).body());
        assertThat(full.width()).isEqualTo(400);
        assertThat(full.height()).isEqualTo(600);
        assertThat(full.carriesMetadata()).isFalse();
        assertThat(MinioClient.keys("pending/")).noneMatch(key -> key.endsWith("/" + id));
        assertThat(MinioClient.keys("images/" + id + "/"))
                .containsExactlyInAnyOrder(
                        "images/" + id + "/full.webp", "images/" + id + "/md.webp", "images/" + id + "/sm.webp");
    }

    @Test
    @DisplayName("an anonymous GET on a pending/ key is refused")
    void pendingKeysAreNotPublic() throws Exception {
        // given an upload that is not confirmed yet
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = upload(tokens, "image/png", ImageFixtures.png(300, 200));
        String key = MinioClient.keys("pending/").stream()
                .filter(k -> k.endsWith("/" + id))
                .findFirst()
                .orElseThrow();

        // when / then
        assertThat(get(MinioClient.objectUrl(key)).statusCode()).isEqualTo(403);
    }

    @Test
    @DisplayName("a Confirm logs no presigned URL and no signature")
    void confirmLogsNoPresignedUrl(CapturedOutput output) throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = upload(tokens, "image/png", ImageFixtures.png(300, 200));

        // when
        confirm(tokens, id);

        // then
        assertThat(output.getAll()).doesNotContain("X-Amz-Signature").doesNotContain("X-Amz-Credential");
        assertThat(output.getAll()).contains(id.toString());
    }
}
