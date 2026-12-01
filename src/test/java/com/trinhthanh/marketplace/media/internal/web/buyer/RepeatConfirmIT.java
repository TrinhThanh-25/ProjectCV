package com.trinhthanh.marketplace.media.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.media.internal.integration.ImageFixtures;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Confirming again, or twice at once (media-upload issue 06, story 9). */
@IntegrationTest
@AutoConfigureMockMvc
class RepeatConfirmIT {

    private final MockMvc mvc;
    private final ImageUploads uploads;
    private final JdbcTemplate jdbc;

    RepeatConfirmIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.uploads = new ImageUploads(mvc);
        this.jdbc = jdbc;
    }

    private String confirmed(Tokens tokens, UUID id) throws Exception {
        return uploads.confirm(tokens, id)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    @Test
    @DisplayName("two sequential Confirms return equal bodies")
    void sequentialConfirms() throws Exception {
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = uploads.upload(tokens, "image/png", ImageFixtures.png(300, 200));

        String first = confirmed(tokens, id);
        String second = confirmed(tokens, id);

        assertThat(second).isEqualTo(first);
    }

    @Test
    @DisplayName("two Confirms released together both return 200 with equal bodies, and the row flips once")
    void concurrentConfirms() throws Exception {
        Tokens tokens = AuthSupport.registerMobile(mvc);
        UUID id = uploads.upload(tokens, "image/png", ImageFixtures.png(300, 200));

        int callers = 2;
        CountDownLatch ready = new CountDownLatch(callers);
        CountDownLatch go = new CountDownLatch(1);
        List<String> bodies = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(callers)) {
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < callers; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return confirmed(tokens, id);
                }));
            }
            ready.await();
            go.countDown();
            for (Future<String> future : futures) {
                bodies.add(future.get());
            }
        }

        assertThat(bodies).hasSize(callers).containsOnly(bodies.get(0));
        assertThat(jdbc.queryForObject("select version from media.images where id = ?", Long.class, id))
                .isEqualTo(1L);
        assertThat(jdbc.queryForObject(
                        "select count(confirmed_at) from media.images where id = ? and status = 'CONFIRMED'",
                        Long.class,
                        id))
                .isEqualTo(1L);
    }
}
