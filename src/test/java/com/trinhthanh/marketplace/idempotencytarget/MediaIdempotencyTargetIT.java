package com.trinhthanh.marketplace.idempotencytarget;

import static com.trinhthanh.marketplace.idempotencytarget.Targets.key;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.seen;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.send;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.util.Objects;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Idempotency-Key target, Media (MED-47/82). Slot request and Confirm are not on the key list: MISSING_CAPABILITY. */
@Tag("idempotency-target")
@IntegrationTest
@AutoConfigureMockMvc
class MediaIdempotencyTargetIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final TestClock clock;

    MediaIdempotencyTargetIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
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
        MockHttpServletRequestBuilder request = key(slot(t), "med82");
        MockHttpServletResponse first = send(mvc, request);
        MockHttpServletResponse second = send(mvc, request);
        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(seen(second)).isEqualTo(seen(first));
        assertThat(Objects.requireNonNull(jdbc.queryForObject("select count(*) from images", Integer.class)))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("MED-47: a same-key Confirm of a missing upload sent twice answers the same refusal")
    void sameKeyConfirm() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        String id = com.jayway.jsonpath.JsonPath.read(send(mvc, slot(t)).getContentAsString(), "$.imageId");
        MockHttpServletRequestBuilder request = key(
                post("/api/v1/me/images/" + id + "/confirm").header(HttpHeaders.AUTHORIZATION, t.bearer()), "med47");
        MockHttpServletResponse first = send(mvc, request);
        assertThat(first.getStatus()).isGreaterThanOrEqualTo(400);
        assertThat(seen(send(mvc, request))).isEqualTo(seen(first));
    }

    @Test
    @DisplayName(
            "MED-83 (decided): a same-key slot request replayed after the URL expired answers the same imageId with a fresh, unexpired URL")
    void replayAfterUrlExpiryIssuesANewUrl() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        MockHttpServletRequestBuilder request = key(slot(t), "med83");
        MockHttpServletResponse first = send(mvc, request);
        assertThat(first.getStatus()).isEqualTo(201);
        String imageId = com.jayway.jsonpath.JsonPath.read(first.getContentAsString(), "$.imageId");
        java.time.Instant oldExpiresAt =
                java.time.Instant.parse(com.jayway.jsonpath.JsonPath.read(first.getContentAsString(), "$.expiresAt"));

        clock.advance(java.time.Duration.ofHours(2));
        Tokens later = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        MockHttpServletResponse replay = send(mvc, key(slot(later), "med83"));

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
