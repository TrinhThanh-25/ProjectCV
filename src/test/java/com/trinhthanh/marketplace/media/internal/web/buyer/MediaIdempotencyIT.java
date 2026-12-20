package com.trinhthanh.marketplace.media.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.response;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.seen;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.util.Objects;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The Idempotency-Key on the Media endpoints: slot request, Confirm, and a fresh presigned URL after expiry. */
@IntegrationTest
@AutoConfigureMockMvc
class MediaIdempotencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final TestClock clock;

    MediaIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    private static MockHttpServletRequestBuilder slot(Tokens t) {
        return post("/api/v1/me/images")
                .header(HttpHeaders.AUTHORIZATION, t.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"contentType":"image/jpeg","sizeBytes":1000}""");
    }

    @Test
    @DisplayName("MED-82: a same-key slot request sent twice allocates one slot and answers the same imageId")
    void sameKeySlotRequest() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        MockHttpServletRequestBuilder request = keyed(slot(t), "med82");
        MockHttpServletResponse first = response(mvc, request);
        MockHttpServletResponse second = response(mvc, request);
        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(seen(second)).isEqualTo(seen(first));
        assertThat(Objects.requireNonNull(jdbc.queryForObject("select count(*) from images", Integer.class)))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("MED-47: a same-key Confirm of a missing upload sent twice answers the same refusal")
    void sameKeyConfirm() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        String id = com.jayway.jsonpath.JsonPath.read(response(mvc, slot(t)).getContentAsString(), "$.imageId");
        MockHttpServletRequestBuilder request = keyed(
                post("/api/v1/me/images/" + id + "/confirm").header(HttpHeaders.AUTHORIZATION, t.bearer()), "med47");
        MockHttpServletResponse first = response(mvc, request);
        assertThat(first.getStatus()).isGreaterThanOrEqualTo(400);
        assertThat(seen(response(mvc, request))).isEqualTo(seen(first));
    }

    @Test
    @DisplayName(
            "MED-83 (decided): a same-key slot request replayed after the URL expired answers the same imageId with a fresh, unexpired URL")
    void replayAfterUrlExpiryIssuesANewUrl() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        MockHttpServletRequestBuilder request = keyed(slot(t), "med83");
        MockHttpServletResponse first = response(mvc, request);
        assertThat(first.getStatus()).isEqualTo(201);
        String imageId = com.jayway.jsonpath.JsonPath.read(first.getContentAsString(), "$.imageId");
        java.time.Instant oldExpiresAt =
                java.time.Instant.parse(com.jayway.jsonpath.JsonPath.read(first.getContentAsString(), "$.expiresAt"));

        clock.advance(java.time.Duration.ofHours(2));
        Tokens later = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        MockHttpServletResponse replay = response(mvc, keyed(slot(later), "med83"));

        assertThat(replay.getStatus()).isEqualTo(201);
        assertThat((String) com.jayway.jsonpath.JsonPath.read(replay.getContentAsString(), "$.imageId"))
                .isEqualTo(imageId);
        java.time.Instant expiresAt =
                java.time.Instant.parse(com.jayway.jsonpath.JsonPath.read(replay.getContentAsString(), "$.expiresAt"));
        // the SDK presigner signs with its own clock, so the URL text can repeat within a second: a new issuance is
        // shown by the expiry, which comes from the injected Clock
        assertThat(expiresAt).isAfter(clock.instant()).isAfter(oldExpiresAt);
        assertThat(Objects.requireNonNull(jdbc.queryForObject("select count(*) from images", Integer.class)))
                .isEqualTo(1);
    }
}
