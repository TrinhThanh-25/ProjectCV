package com.trinhthanh.marketplace.media.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.media.internal.integration.ImageFixtures;
import com.trinhthanh.marketplace.media.internal.integration.ImageStorage;
import com.trinhthanh.marketplace.media.internal.service.PendingImageCleanupService;
import com.trinhthanh.marketplace.media.internal.service.ProcessingPermits;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MinioClient;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * A Confirm that waits for a processing permit while something else removes its raw upload (media-upload issue 06,
 * story 9; error 0044). The cap is 1 and the test holds the only permit, so the Confirm under test is parked after its
 * size check and before its read, which is the window the race needs.
 */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(
        properties = {"marketplace.media.processing.max-concurrent=1", "marketplace.media.processing.permit-wait=PT30S"
        })
class ConfirmRaceIT {

    private final MockMvc mvc;
    private final ImageUploads uploads;
    private final ProcessingPermits permits;
    private final ImageStorage storage;
    private final PendingImageCleanupService cleanup;
    private final TestClock clock;
    private final JdbcTemplate jdbc;

    ConfirmRaceIT(
            MockMvc mvc,
            ProcessingPermits permits,
            ImageStorage storage,
            PendingImageCleanupService cleanup,
            TestClock clock,
            JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.uploads = new ImageUploads(mvc);
        this.permits = permits;
        this.storage = storage;
        this.cleanup = cleanup;
        this.clock = clock;
        this.jdbc = jdbc;
    }

    /** Starts a Confirm on its own thread and returns once it is waiting for a processing permit. */
    private FutureTask<MockHttpServletResponse> confirmParkedOnPermit(Tokens tokens, UUID id) {
        FutureTask<MockHttpServletResponse> confirm =
                new FutureTask<>(() -> uploads.confirm(tokens, id).andReturn().getResponse());
        Thread thread = Thread.ofPlatform().name("parked-confirm").start(confirm);
        await().atMost(Duration.ofSeconds(10)).until(() -> waitsForPermit(thread));
        return confirm;
    }

    private static boolean waitsForPermit(Thread thread) {
        return Arrays.stream(thread.getStackTrace())
                .anyMatch(frame -> frame.getClassName().equals(ProcessingPermits.class.getName())
                        && frame.getMethodName().equals("acquire"));
    }

    private static String rawKey(UUID owner, UUID id) {
        return "pending/" + owner + "/" + id;
    }

    private UUID ownerOf(UUID id) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select owner_id from media.images where id = ?", UUID.class, id));
    }

    @Test
    @DisplayName("a Confirm that waited while another Confirm finished returns 200 with the same body")
    void anotherConfirmFinishedFirst() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = uploads.upload(tokens, "image/png", ImageFixtures.png(300, 200));
        String raw = rawKey(ownerOf(id), id);

        // when
        FutureTask<MockHttpServletResponse> waiting;
        permits.acquire();
        try {
            waiting = confirmParkedOnPermit(tokens, id);
            // The other Confirm's two visible effects, in its order: flip the row, then delete the raw upload.
            // A real one can't be paused between processing and the delete, so the test plays them.
            jdbc.update("""
                    update media.images set status = 'CONFIRMED', width = 300, height = 200,
                        confirmed_at = now(), version = version + 1
                    where id = ?""", id);
            storage.delete(raw);
        } finally {
            permits.release();
        }

        // then
        MockHttpServletResponse response = waiting.get();
        assertThat(response.getStatus()).isEqualTo(200);
        String repeat = uploads.confirm(tokens, id).andReturn().getResponse().getContentAsString();
        assertThat(response.getContentAsString()).isEqualTo(repeat);
    }

    @Test
    @DisplayName("a Confirm that waited while the cleanup job discarded its Image returns 404")
    void cleanupJobWonWhileWaiting() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = uploads.upload(tokens, "image/png", ImageFixtures.png(300, 200));
        UUID owner = ownerOf(id);

        // when
        FutureTask<MockHttpServletResponse> waiting;
        permits.acquire();
        try {
            waiting = confirmParkedOnPermit(tokens, id);
            clock.advance(Duration.ofHours(25));
            assertThat(cleanup.discardStale()).isPositive();
            assertThat(storage.sizeOf(rawKey(owner, id))).isEmpty();
        } finally {
            permits.release();
        }

        // then
        MockHttpServletResponse response = waiting.get();
        assertThat(response.getStatus()).isEqualTo(404);
        assertThat((String) JsonPath.read(response.getContentAsString(), "$.code"))
                .isEqualTo("MEDIA_IMAGE_NOT_FOUND");
        assertThat(MinioClient.keys("images/" + id)).isEmpty();
    }
}
