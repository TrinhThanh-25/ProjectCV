package com.trinhthanh.marketplace.media.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.trinhthanh.marketplace.media.internal.integration.ImageFixtures;
import com.trinhthanh.marketplace.media.internal.integration.ImageFixtures.Webp;
import com.trinhthanh.marketplace.media.internal.integration.ImageStorage;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit, MED-50 and MED-52 (P0): the raw upload at a staging key is replaced after a Confirm passed its
 * size check and before it reads the object. A Confirm is parked right before its read ({@code ImageStorage.read},
 * a spy that only waits). The published sizes and the row must come from one source, and an Image that is already
 * CONFIRMED must never have its content replaced by a later Confirm.
 */
@IntegrationTest
@AutoConfigureMockMvc
class MediaConfirmConsistencyIT {

    private final MockMvc mvc;
    private final ImageUploads uploads;
    private final JdbcTemplate jdbc;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private @Nullable MethodGate gate;

    @MockitoSpyBean
    ImageStorage storage;

    MediaConfirmConsistencyIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.uploads = new ImageUploads(mvc);
        this.jdbc = jdbc;
    }

    @AfterEach
    void stopWorkers() {
        if (gate != null) {
            gate.release();
        }
        pool.shutdownNow();
    }

    private String rawKey(UUID id) {
        UUID owner =
                Objects.requireNonNull(jdbc.queryForObject("select owner_id from images where id = ?", UUID.class, id));
        return "pending/" + owner + "/" + id;
    }

    private Webp published(UUID id, String size) {
        byte[] bytes = storage.read("images/" + id + "/" + size + ".webp").orElseThrow();
        return Webp.read(bytes);
    }

    private Map<String, @Nullable Object> row(UUID id) {
        return jdbc.queryForMap("select status, width, height from images where id = ?", id);
    }

    private Future<MockHttpServletResponse> confirmParkedBeforeRead(Tokens tokens, UUID id) throws Exception {
        MethodGate parked = MethodGate.pauseBefore(MethodGate.argumentIs(0, rawKey(id)));
        gate = parked;
        doAnswer(parked.answer()).when(storage).read(any());
        Future<MockHttpServletResponse> confirm =
                pool.submit(() -> uploads.confirm(tokens, id).andReturn().getResponse());
        parked.awaitParked();
        return confirm;
    }

    @Test
    @DisplayName(
            "MED-50: a raw upload replaced after the size check yields a row and sizes from one source, or a refusal")
    void replacedRawUploadGivesOneConsistentSource() throws Exception {
        // given a Confirm parked after its size check, before it reads the object
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = uploads.upload(tokens, "image/png", ImageFixtures.png(400, 300));
        Future<MockHttpServletResponse> confirm = confirmParkedBeforeRead(tokens, id);

        // when another upload to the same staging key lands (a different picture), then the Confirm reads
        storage.write(rawKey(id), "image/png", ImageFixtures.png(300, 200));
        Objects.requireNonNull(gate).release();
        MockHttpServletResponse response = confirm.get(30, TimeUnit.SECONDS);

        // then either the Confirm refused (nothing published), or the row and every size describe the same picture
        if (response.getStatus() == 200) {
            Map<String, @Nullable Object> row = row(id);
            double rowRatio = ((Number) Objects.requireNonNull(row.get("width"))).doubleValue()
                    / ((Number) Objects.requireNonNull(row.get("height"))).doubleValue();
            for (String size : new String[] {"full", "md", "sm"}) {
                Webp webp = published(id, size);
                assertThat((double) webp.width() / webp.height())
                        .as("aspect of the %s size against the row", size)
                        .isCloseTo(rowRatio, org.assertj.core.data.Offset.offset(0.05));
            }
        } else {
            assertThat(response.getStatus()).isGreaterThanOrEqualTo(400);
            assertThat(jdbc.queryForList("select status from images where id = ?", String.class, id))
                    .as("a refused Confirm leaves no CONFIRMED row")
                    .doesNotContain("CONFIRMED");
        }
    }

    @Test
    @DisplayName("MED-52: a second Confirm that read different content cannot replace an already confirmed Image")
    void laterConfirmCannotReplaceConfirmedContent() throws Exception {
        // given a Confirm B parked after its size check, before it reads the object
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = uploads.upload(tokens, "image/png", ImageFixtures.png(400, 300));
        Future<MockHttpServletResponse> second = confirmParkedBeforeRead(tokens, id);

        // when another Confirm A finishes first (400x300 content), then a different picture lands at the staging key
        MockHttpServletResponse first = uploads.confirm(tokens, id).andReturn().getResponse();
        assertThat(first.getStatus()).isEqualTo(200);
        Webp confirmedFull = published(id, "full");
        storage.write(rawKey(id), "image/png", ImageFixtures.png(300, 200));
        Objects.requireNonNull(gate).release();
        MockHttpServletResponse late = second.get(30, TimeUnit.SECONDS);

        // then the confirmed content is unchanged: same status, same row, same published pixels
        assertThat(late.getStatus()).isIn(200, 404, 409, 422);
        assertThat(row(id))
                .containsEntry("status", "CONFIRMED")
                .containsEntry("width", 400)
                .containsEntry("height", 300);
        Webp after = published(id, "full");
        assertThat(after.width()).as("confirmed full size width").isEqualTo(confirmedFull.width());
        assertThat(after.height()).as("confirmed full size height").isEqualTo(confirmedFull.height());
    }

    @Test
    @DisplayName(
            "MED-51: the raw upload deleted after the size check refuses the Confirm, leaves PENDING and publishes nothing")
    void stagingObjectDeletedDuringConfirm() throws Exception {
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = uploads.upload(tokens, "image/png", ImageFixtures.png(400, 300));
        Future<MockHttpServletResponse> confirm = confirmParkedBeforeRead(tokens, id);

        storage.delete(rawKey(id));
        Objects.requireNonNull(gate).release();
        MockHttpServletResponse response = confirm.get(30, TimeUnit.SECONDS);

        assertThat(response.getStatus()).isBetween(400, 499);
        assertThat(jdbc.queryForObject("select status from images where id = ?", String.class, id))
                .isEqualTo("PENDING");
        assertThat(storage.read("images/" + id + "/full.webp")).isEmpty();
    }
}
