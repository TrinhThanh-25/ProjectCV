package com.trinhthanh.marketplace.media.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.media.internal.integration.ImageFixtures;
import com.trinhthanh.marketplace.media.internal.web.buyer.ImageUploads.Slot;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MinioClient;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * A Confirm that cannot succeed, and another User's Image (media-upload issue 04, stories 7, 8 and 10). The row checks
 * read {@code media.images} directly: the API has no way to show a PENDING or a deleted Image.
 */
@IntegrationTest
@AutoConfigureMockMvc
class ConfirmFailuresIT {

    private final MockMvc mvc;
    private final ImageUploads uploads;
    private final JdbcTemplate jdbc;

    ConfirmFailuresIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.uploads = new ImageUploads(mvc);
        this.jdbc = jdbc;
    }

    /** The Image's status, or empty if its row is gone. The column is NOT NULL. */
    private List<String> statusOf(UUID id) {
        return jdbc.query("select status from media.images where id = ?", (row, n) -> row.getString(1), id).stream()
                .map(Objects::requireNonNull)
                .toList();
    }

    private static List<String> rawUploadsOf(UUID id) {
        return MinioClient.keys("pending/").stream()
                .filter(key -> key.endsWith("/" + id))
                .toList();
    }

    private void assertRejected(Tokens tokens, UUID id) throws Exception {
        uploads.confirm(tokens, id)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("MEDIA_IMAGE_REJECTED"))
                .andExpect(jsonPath("$.detail").isNotEmpty());
        assertThat(statusOf(id)).isEmpty();
        assertThat(rawUploadsOf(id)).isEmpty();
    }

    @Test
    @DisplayName("Confirm before the upload is 409 and leaves the Image PENDING; Confirm after the upload succeeds")
    void confirmBeforeUpload() throws Exception {
        // given a slot with nothing PUT to it yet
        Tokens tokens = AuthSupport.registerMobile(mvc);
        byte[] file = ImageFixtures.png(300, 200);
        Slot slot = uploads.requestSlot(tokens, "image/png", file.length);

        // when / then
        uploads.confirm(tokens, slot.imageId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEDIA_IMAGE_NOT_UPLOADED"));
        assertThat(statusOf(slot.imageId())).containsExactly("PENDING");

        // and once the file is up, the same Image confirms
        ImageUploads.put(slot, file);
        uploads.confirm(tokens, slot.imageId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(slot.imageId().toString()));
        assertThat(statusOf(slot.imageId())).containsExactly("CONFIRMED");
    }

    @Test
    @DisplayName("a text file declared as image/png is rejected with 422, and its row and object are gone")
    void textFileIsRejected() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = uploads.upload(tokens, "image/png", ImageFixtures.text());
        assertThat(rawUploadsOf(id)).hasSize(1);

        // when / then
        assertRejected(tokens, id);
    }

    @Test
    @DisplayName("a PNG whose long edge is 10,001 px is rejected with 422")
    void tooWideIsRejected() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = uploads.upload(tokens, "image/png", ImageFixtures.png(10_001, 200));

        // when / then
        assertRejected(tokens, id);
    }

    @Test
    @DisplayName("a PNG whose short edge is 99 px is rejected with 422")
    void tooNarrowIsRejected() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = uploads.upload(tokens, "image/png", ImageFixtures.png(99, 500));

        // when / then
        assertRejected(tokens, id);
    }

    @Test
    @DisplayName("a PNG with a valid header that does not decode is rejected with 422")
    void undecodableIsRejected() throws Exception {
        // given a real PNG cut short after its header, so the dimensions read but the pixels do not
        Tokens tokens = AuthSupport.registerMobile(mvc);
        byte[] png = ImageFixtures.png(300, 200);
        byte[] truncated = Arrays.copyOf(png, 40);
        UUID id = uploads.upload(tokens, "image/png", truncated);

        // when / then
        assertRejected(tokens, id);
    }

    @Test
    @DisplayName("a stored object whose size differs from the declared size is rejected with 422")
    void sizeMismatchIsRejected() throws Exception {
        // given a slot for 300 × 200, and an object of another length in its place (the presigned PUT would refuse it)
        Tokens tokens = AuthSupport.registerMobile(mvc);
        byte[] declared = ImageFixtures.png(300, 200);
        Slot slot = uploads.requestSlot(tokens, "image/png", declared.length);
        ImageUploads.put(slot, declared);
        String key = rawUploadsOf(slot.imageId()).getFirst();
        MinioClient.put(key, "image/png", ImageFixtures.png(400, 300));

        // when / then
        assertRejected(tokens, slot.imageId());
    }

    @Test
    @DisplayName("another User's Image is 404, never 403, and stays untouched")
    void anotherUsersImageIsNotFound() throws Exception {
        // given A's uploaded Image
        Tokens owner = AuthSupport.registerMobile(mvc);
        Tokens other = AuthSupport.registerMobile(mvc);
        UUID id = uploads.upload(owner, "image/png", ImageFixtures.png(300, 200));

        // when B Confirms it
        uploads.confirm(other, id)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEDIA_IMAGE_NOT_FOUND"));

        // then A's Image is as it was, and A can still Confirm it
        assertThat(statusOf(id)).containsExactly("PENDING");
        assertThat(rawUploadsOf(id)).hasSize(1);
        uploads.confirm(owner, id).andExpect(status().isOk());
    }

    @Test
    @DisplayName("an unknown Image ID is 404")
    void unknownImageIsNotFound() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);

        // when / then
        uploads.confirm(tokens, UUID.randomUUID())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEDIA_IMAGE_NOT_FOUND"));
    }
}
