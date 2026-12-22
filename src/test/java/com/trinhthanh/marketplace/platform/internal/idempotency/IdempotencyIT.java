package com.trinhthanh.marketplace.platform.internal.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.TestJwt;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** The idempotency store through the test-only endpoint (spec: Testing Decisions). */
@IntegrationTest
@AutoConfigureMockMvc
@Import(IdempotencyTestConfiguration.class)
class IdempotencyIT {

    private static final String A = "/api/v1/me/idempotent-a";
    private static final String B = "/api/v1/me/idempotent-b";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TestClock clock;

    @Autowired
    com.trinhthanh.marketplace.platform.internal.repository.IdempotencyKeyRepository keys;

    private static String body(String name) {
        return "{\"name\":\"" + name + "\"}";
    }

    private ResultActions send(String path, String token, @org.jspecify.annotations.Nullable String key, String name)
            throws Exception {
        var request = post(path)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(name));
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        return mvc.perform(request);
    }

    private static String token(UUID user) {
        return TestJwt.token().subject(user.toString()).build();
    }

    private int probeRows() {
        return java.util.Objects.requireNonNull(
                jdbc.queryForObject("select count(*) from idempotency_probe", Integer.class));
    }

    private int keyRows() {
        return java.util.Objects.requireNonNull(
                jdbc.queryForObject("select count(*) from idempotency_keys", Integer.class));
    }

    @Test
    @DisplayName("A retry with the same key replays the first status and body, with one business row")
    void retryReplaysStatusAndBody() throws Exception {
        String token = token(UUID.randomUUID());
        String key = UUID.randomUUID().toString();

        String first = send(A, token, key, "one")
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String second = send(A, token, key, "one")
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(second).isEqualTo(first);
        assertThat(probeRows()).isEqualTo(1);
    }

    @Test
    @DisplayName("A retry from a new Session (another access token of the same User) replays")
    void retryFromNewSessionReplays() throws Exception {
        UUID user = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        String first =
                send(A, token(user), key, "one").andReturn().getResponse().getContentAsString();

        String retry = send(A, token(user), key, "one")
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(retry).isEqualTo(first);
        assertThat(probeRows()).isEqualTo(1);
    }

    @Test
    @DisplayName("A request the service rejects leaves no key, so the retry with the same key runs again")
    void failedRequestLeavesNoKey() throws Exception {
        String token = token(UUID.randomUUID());
        String key = UUID.randomUUID().toString();

        send(A, token, key, IdempotencyTestConfiguration.REJECTED).andExpect(status().is(422));
        assertThat(keyRows()).isZero();
        send(A, token, key, "ok").andExpect(status().isCreated());

        assertThat(probeRows()).isEqualTo(1);
        assertThat(keyRows()).isEqualTo(1);
    }

    @Test
    @DisplayName("A keyed request whose transaction fails at the end answers a Problem with a code")
    void commitFailureAnswersAProblem() throws Exception {
        org.mockito.Mockito.doThrow(new org.springframework.dao.DataAccessResourceFailureException("store is down"))
                .when(keys)
                .storeResponse(
                        org.mockito.ArgumentMatchers.any(),
                        org.mockito.ArgumentMatchers.any(),
                        org.mockito.ArgumentMatchers.any());

        send(A, token(UUID.randomUUID()), UUID.randomUUID().toString(), "ok")
                .andExpect(status().is(500))
                .andExpect(jsonPath("$.code").isNotEmpty());
    }

    @Test
    @DisplayName("The same key with a different body is 422 IDEMPOTENCY_KEY_PAYLOAD_MISMATCH")
    void sameKeyDifferentBodyIs422() throws Exception {
        String token = token(UUID.randomUUID());
        String key = UUID.randomUUID().toString();
        send(A, token, key, "one").andExpect(status().isCreated());

        send(A, token, key, "two")
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_PAYLOAD_MISMATCH"));

        assertThat(probeRows()).isEqualTo(1);
    }

    @Test
    @DisplayName("The same key and body on another path is 422 IDEMPOTENCY_KEY_PAYLOAD_MISMATCH")
    void sameKeyOtherPathIs422() throws Exception {
        String token = token(UUID.randomUUID());
        String key = UUID.randomUUID().toString();
        send(A, token, key, "one").andExpect(status().isCreated());

        send(B, token, key, "one")
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_PAYLOAD_MISMATCH"));
    }

    @Test
    @DisplayName("A missing Idempotency-Key is 400 VALIDATION_FAILED naming the header, and stores nothing")
    void missingKeyIs400() throws Exception {
        send(A, token(UUID.randomUUID()), null, "one")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("Idempotency-Key"));

        assertThat(keyRows()).isZero();
        assertThat(probeRows()).isZero();
    }

    @Test
    @DisplayName("A key that is not a UUID is 400 VALIDATION_FAILED naming the header, and stores nothing")
    void malformedKeyIs400() throws Exception {
        send(A, token(UUID.randomUUID()), "not-a-uuid", "one")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("Idempotency-Key"));

        assertThat(keyRows()).isZero();
        assertThat(probeRows()).isZero();
    }

    @Test
    @DisplayName("A blank Idempotency-Key is 400 VALIDATION_FAILED naming the header, and stores nothing")
    void blankKeyIs400() throws Exception {
        send(A, token(UUID.randomUUID()), " ", "one")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("Idempotency-Key"));

        assertThat(keyRows()).isZero();
        assertThat(probeRows()).isZero();
    }

    @Test
    @DisplayName("Keys are separate per User: another User's request with the same key does its own work")
    void keysAreSeparatePerUser() throws Exception {
        String key = UUID.randomUUID().toString();
        send(A, token(UUID.randomUUID()), key, "from-a").andExpect(status().isCreated());

        send(A, token(UUID.randomUUID()), key, "from-b")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("from-b"));

        assertThat(keyRows()).isEqualTo(2);
        assertThat(probeRows()).isEqualTo(2);
    }

    @Test
    @DisplayName("A key older than 24 hours counts as new: the same key does fresh work")
    void expiredKeyRunsAgain() throws Exception {
        UUID user = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        send(A, token(user), key, "first").andExpect(status().isCreated());

        clock.advance(Duration.ofHours(24).plusMinutes(1));

        // The first token expired with the clock; a User signed in later holds a fresh one.
        String later = TestJwt.token()
                .subject(user.toString())
                .expiresAt(java.time.Instant.now(clock).plus(Duration.ofMinutes(15)))
                .build();
        send(A, later, key, "second")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("second"));
        assertThat(keyRows()).isEqualTo(1);
        assertThat(probeRows()).isEqualTo(2);
    }

    @Test
    @DisplayName("The OpenAPI spec shows Idempotency-Key as a required uuid header, and no key/hash query parameters")
    void openApiShowsRequiredUuidHeader() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/me/idempotent-a'].post.parameters.length()")
                        .value(1))
                .andExpect(jsonPath("$.paths['/api/v1/me/idempotent-a'].post.parameters[0].name")
                        .value("Idempotency-Key"))
                .andExpect(jsonPath("$.paths['/api/v1/me/idempotent-a'].post.parameters[0].in")
                        .value("header"))
                .andExpect(jsonPath("$.paths['/api/v1/me/idempotent-a'].post.parameters[0].required")
                        .value(true))
                .andExpect(jsonPath("$.paths['/api/v1/me/idempotent-a'].post.parameters[0].schema.format")
                        .value("uuid"));
    }
}
