package com.trinhthanh.marketplace.media.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.media.internal.integration.ImageFixtures;
import com.trinhthanh.marketplace.media.internal.service.ProcessingPermits;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** The processing cap (media-upload issue 06, story 15), with the cap at 1 and the wait at 1 s. */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(
        properties = {"marketplace.media.processing.max-concurrent=1", "marketplace.media.processing.permit-wait=PT1S"})
class ProcessingCapIT {

    private final MockMvc mvc;
    private final ImageUploads uploads;
    private final JdbcTemplate jdbc;
    private final ProcessingPermits permits;

    ProcessingCapIT(MockMvc mvc, JdbcTemplate jdbc, ProcessingPermits permits) {
        this.mvc = mvc;
        this.uploads = new ImageUploads(mvc);
        this.jdbc = jdbc;
        this.permits = permits;
    }

    @Test
    @DisplayName("with the only permit held, a Confirm is 503 with Retry-After and the Image stays PENDING")
    void busy() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = uploads.upload(tokens, "image/png", ImageFixtures.png(300, 200));

        // when
        permits.acquire();
        try {
            uploads.confirm(tokens, id)
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.code").value("MEDIA_PROCESSING_BUSY"))
                    .andExpect(header().exists("Retry-After"));
        } finally {
            permits.release();
        }

        // then
        assertThat(jdbc.queryForObject("select status from media.images where id = ?", String.class, id))
                .isEqualTo("PENDING");
    }

    @Test
    @DisplayName("once the permit is free again, the Confirm that was refused as busy succeeds")
    void busyConfirmSucceedsOnRetry() throws Exception {
        // given a Confirm refused while the only permit was held
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = uploads.upload(tokens, "image/png", ImageFixtures.png(300, 200));
        permits.acquire();
        try {
            uploads.confirm(tokens, id).andExpect(status().isServiceUnavailable());
        } finally {
            permits.release();
        }

        // when / then the same Confirm is repeated
        uploads.confirm(tokens, id).andExpect(status().isOk());
    }

    @Test
    @DisplayName("a Confirm that fails still releases its permit")
    void failureReleasesPermit() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID bad = uploads.upload(tokens, "image/png", new byte[] {1, 2, 3, 4});

        // when
        uploads.confirm(tokens, bad).andExpect(status().isUnprocessableContent());

        // then
        UUID good = uploads.upload(tokens, "image/png", ImageFixtures.png(300, 200));
        uploads.confirm(tokens, good).andExpect(status().isOk());
    }
}
