package com.trinhthanh.marketplace.media.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** Confirming an uploaded Image and reading its public URLs (media-upload issue 03, stories 3, 4, 5, 12 and 16). */
@IntegrationTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class ConfirmImageIT {

    private final MockMvc mvc;
    private final ImageUploads uploads;
    private final ImageUrls imageUrls;
    private final JdbcTemplate jdbc;

    ConfirmImageIT(MockMvc mvc, ImageUrls imageUrls, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.uploads = new ImageUploads(mvc);
        this.imageUrls = imageUrls;
        this.jdbc = jdbc;
    }

    private UUID upload(Tokens tokens, String contentType, byte[] file) throws Exception {
        return uploads.upload(tokens, contentType, file);
    }

    private MockHttpServletResponse confirm(Tokens tokens, UUID id) throws Exception {
        return uploads.confirm(tokens, id)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
    }

    private static HttpResponse<byte[]> get(String url) throws Exception {
        return ImageUploads.get(url);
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
    @DisplayName("Confirm records the confirming User as updated_by, like every other write of the row")
    void confirmRecordsUpdatedBy() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = upload(tokens, "image/png", ImageFixtures.png(400, 300));
        jdbc.update("update media.images set updated_by = null where id = ?", id);

        // when
        confirm(tokens, id);

        // then
        assertThat(jdbc.queryForObject(
                        "select updated_by = owner_id from media.images where id = ?", Boolean.class, id))
                .isTrue();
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
