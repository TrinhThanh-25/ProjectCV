package com.trinhthanh.marketplace.media.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

import com.trinhthanh.marketplace.media.internal.integration.ImageFixtures;
import com.trinhthanh.marketplace.media.internal.integration.ImageStorage;
import com.trinhthanh.marketplace.media.internal.repository.ImageRepository;
import com.trinhthanh.marketplace.media.internal.service.PendingImageCleanupService;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit P1, storage faults during Confirm (MED-56, 57, 62, 64). A fault comes from a spy on
 * {@code ImageStorage} that throws at a chosen call. The guarantees: a CONFIRMED row always has all its published
 * sizes, a failed Confirm leaves no CONFIRMED row, and a retry after the fault clears ends CONFIRMED with all sizes.
 */
@IntegrationTest
@AutoConfigureMockMvc
class MediaStorageFaultIT {

    private static final List<String> SIZES = List.of("full", "md", "sm");

    private final MockMvc mvc;
    private final ImageUploads uploads;
    private final JdbcTemplate jdbc;

    @MockitoSpyBean
    ImageStorage storage;

    @MockitoSpyBean
    ImageRepository imageRepository;

    @org.springframework.beans.factory.annotation.Autowired
    PendingImageCleanupService cleanup;

    @org.springframework.beans.factory.annotation.Autowired
    TestClock clock;

    MediaStorageFaultIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.uploads = new ImageUploads(mvc);
        this.jdbc = jdbc;
    }

    @AfterEach
    void clearFaults() {
        Mockito.reset(storage);
        Mockito.reset(imageRepository);
    }

    private static UncheckedIOException fault() {
        return new UncheckedIOException(new IOException("injected storage fault"));
    }

    private String status(UUID id) {
        return java.util.Objects.requireNonNull(
                jdbc.queryForObject("select status from images where id = ?", String.class, id));
    }

    private void assertAllSizesPublished(UUID id) {
        for (String size : SIZES) {
            assertThat(storage.read("images/" + id + "/" + size + ".webp"))
                    .as("published %s size", size)
                    .isPresent();
        }
    }

    private UUID uploaded(Tokens t) throws Exception {
        return uploads.upload(t, "image/png", ImageFixtures.png(400, 300));
    }

    private void assertRetrySucceeds(Tokens t, UUID id) throws Exception {
        Mockito.reset(storage);
        Mockito.reset(imageRepository);
        assertThat(uploads.confirm(t, id).andReturn().getResponse().getStatus()).isEqualTo(200);
        assertThat(status(id)).isEqualTo("CONFIRMED");
        assertAllSizesPublished(id);
    }

    @Test
    @DisplayName(
            "MED-56: a storage fault before the first output is written leaves no CONFIRMED row, and a retry confirms")
    void faultBeforeTheFirstOutput() throws Exception {
        Tokens t = AuthSupport.registerMobile(mvc);
        UUID id = uploaded(t);
        doThrow(fault()).when(storage).write(any(), any(), any());
        MockHttpServletResponse r = uploads.confirm(t, id).andReturn().getResponse();
        assertThat(r.getStatus()).isGreaterThanOrEqualTo(400);
        assertThat(status(id)).isNotEqualTo("CONFIRMED");
        assertRetrySucceeds(t, id);
    }

    @Test
    @DisplayName("MED-57: a fault between output writes leaves no CONFIRMED row, and a retry publishes every size")
    void faultBetweenOutputs() throws Exception {
        Tokens t = AuthSupport.registerMobile(mvc);
        UUID id = uploaded(t);
        AtomicInteger writes = new AtomicInteger();
        doAnswer(call -> {
                    if (writes.incrementAndGet() == 2) {
                        throw fault();
                    }
                    return call.callRealMethod();
                })
                .when(storage)
                .write(any(), any(), any());
        MockHttpServletResponse r = uploads.confirm(t, id).andReturn().getResponse();
        assertThat(r.getStatus()).isGreaterThanOrEqualTo(400);
        assertThat(status(id)).isNotEqualTo("CONFIRMED");
        assertRetrySucceeds(t, id);
    }

    @Test
    @DisplayName("MED-62: a fault deleting the raw staging object never leaves a CONFIRMED row without its sizes")
    void faultDeletingTheStagingObject() throws Exception {
        Tokens t = AuthSupport.registerMobile(mvc);
        UUID id = uploaded(t);
        doThrow(fault()).when(storage).delete(any());
        MockHttpServletResponse r = uploads.confirm(t, id).andReturn().getResponse();
        if ("CONFIRMED".equals(status(id))) {
            assertAllSizesPublished(id);
        } else {
            assertThat(r.getStatus()).isGreaterThanOrEqualTo(400);
        }
        assertRetrySucceeds(t, id);
    }

    @Test
    @DisplayName(
            "MED-64: storage unavailable while reading the raw upload leaves no CONFIRMED row, and a retry confirms")
    void storageUnavailableDuringConfirm() throws Exception {
        Tokens t = AuthSupport.registerMobile(mvc);
        UUID id = uploaded(t);
        doThrow(fault()).when(storage).read(any());
        MockHttpServletResponse r = uploads.confirm(t, id).andReturn().getResponse();
        assertThat(r.getStatus()).isGreaterThanOrEqualTo(400);
        assertThat(status(id)).isNotEqualTo("CONFIRMED");
        assertRetrySucceeds(t, id);
    }

    @Test
    @DisplayName(
            "MED-58: a fault after every output was written, before the row is updated, leaves PENDING and a retry converges")
    void faultAfterAllOutputsBeforeTheUpdate() throws Exception {
        Tokens t = AuthSupport.registerMobile(mvc);
        UUID id = uploaded(t);
        AtomicInteger writes = new AtomicInteger();
        doAnswer(call -> {
                    Object result = call.callRealMethod();
                    if (writes.incrementAndGet() == SIZES.size()) {
                        throw fault();
                    }
                    return result;
                })
                .when(storage)
                .write(any(), any(), any());
        assertThat(uploads.confirm(t, id).andReturn().getResponse().getStatus()).isGreaterThanOrEqualTo(400);
        assertThat(status(id)).isNotEqualTo("CONFIRMED");
        assertRetrySucceeds(t, id);
    }

    @Test
    @DisplayName(
            "MED-59: a fault during the row update leaves PENDING, never CONFIRMED without outputs, and a retry converges")
    void faultDuringTheRowUpdate() throws Exception {
        Tokens t = AuthSupport.registerMobile(mvc);
        UUID id = uploaded(t);
        doThrow(new IllegalStateException("injected database fault"))
                .when(imageRepository)
                .confirm(
                        any(),
                        org.mockito.ArgumentMatchers.anyInt(),
                        org.mockito.ArgumentMatchers.anyInt(),
                        any(),
                        any());
        assertThat(uploads.confirm(t, id).andReturn().getResponse().getStatus()).isGreaterThanOrEqualTo(400);
        assertThat(status(id)).isNotEqualTo("CONFIRMED");
        assertRetrySucceeds(t, id);
    }

    @Test
    @DisplayName(
            "MED-61: a Confirm whose response was lost can be sent again and answers the same Image with the same URLs")
    void retryAfterALostResponse() throws Exception {
        Tokens t = AuthSupport.registerMobile(mvc);
        UUID id = uploaded(t);
        MockHttpServletResponse first = uploads.confirm(t, id).andReturn().getResponse();
        MockHttpServletResponse again = uploads.confirm(t, id).andReturn().getResponse();
        assertThat(first.getStatus()).isEqualTo(200);
        assertThat(again.getStatus()).isEqualTo(200);
        assertThat(again.getContentAsString()).isEqualTo(first.getContentAsString());
        assertAllSizesPublished(id);
    }

    @Test
    @DisplayName("MED-49: cleanup running after a Confirm removes neither the CONFIRMED row nor its sizes")
    void cleanupAfterConfirmKeepsTheImage() throws Exception {
        Tokens t = AuthSupport.registerMobile(mvc);
        UUID id = uploaded(t);
        assertThat(uploads.confirm(t, id).andReturn().getResponse().getStatus()).isEqualTo(200);
        clock.advance(Duration.ofDays(2));
        cleanup.discardStale();
        assertThat(status(id)).isEqualTo("CONFIRMED");
        assertAllSizesPublished(id);
    }
}
