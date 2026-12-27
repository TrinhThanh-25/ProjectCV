package com.trinhthanh.marketplace.platform.internal.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.TestJwt;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** The contended write of the store: the key insert (concurrency.md#idempotent-requests). */
@IntegrationTest
@AutoConfigureMockMvc
@Import(IdempotencyTestConfiguration.class)
class IdempotencyRaceIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    @DisplayName("Ten parallel requests with one key do the work once and all answer the same 201")
    void parallelRequestsWithOneKeyCreateOneResult() throws Exception {
        String token = TestJwt.token().subject(UUID.randomUUID().toString()).build();
        String key = UUID.randomUUID().toString();

        List<MockHttpServletResponse> responses = RaceSupport.raceAll(
                10,
                () -> mvc.perform(post("/api/v1/me/idempotent-a")
                                .header("Authorization", "Bearer " + token)
                                .header("Idempotency-Key", key)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"one\"}"))
                        .andReturn()
                        .getResponse());

        assertThat(responses)
                .allSatisfy(response -> assertThat(response.getStatus()).isEqualTo(201));
        assertThat(responses.stream()
                        .map(r -> {
                            try {
                                return r.getContentAsString();
                            } catch (java.io.UnsupportedEncodingException e) {
                                throw new IllegalStateException(e);
                            }
                        })
                        .distinct())
                .hasSize(1);
        assertThat(jdbc.queryForObject("select count(*) from idempotency_probe", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from idempotency_keys", Integer.class))
                .isEqualTo(1);
    }
}
