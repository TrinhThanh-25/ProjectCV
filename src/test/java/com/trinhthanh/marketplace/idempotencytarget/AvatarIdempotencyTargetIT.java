package com.trinhthanh.marketplace.idempotencytarget;

import static com.trinhthanh.marketplace.idempotencytarget.Targets.key;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.seen;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.send;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.UUID;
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

/** Idempotency-Key target, Avatar (AVT-22, AVT-25). A PUT takes no key (concurrency.md L24): MISSING_CAPABILITY. */
@Tag("idempotency-target")
@IntegrationTest
@AutoConfigureMockMvc
class AvatarIdempotencyTargetIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final ConfirmedImages images;

    AvatarIdempotencyTargetIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.images = new ConfirmedImages(mvc);
    }

    private static MockHttpServletRequestBuilder avatar(Tokens t, UUID image) {
        return put("/api/v1/me/profile/avatar")
                .header(HttpHeaders.AUTHORIZATION, t.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"imageId":"%s"}""".formatted(image));
    }

    @Test
    @DisplayName("AVT-22: a same-key assignment sent twice answers the same body and leaves the Avatar set")
    void sameKeyAssignment() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        UUID image = images.confirmedJpeg(t);
        MockHttpServletRequestBuilder request = key(avatar(t, image), "avt22");
        MockHttpServletResponse first = send(mvc, request);
        MockHttpServletResponse second = send(mvc, request);
        assertThat(first.getStatus()).isEqualTo(200);
        assertThat(seen(second)).isEqualTo(seen(first));
    }

    @Test
    @DisplayName("AVT-25: a same-key assignment replayed after a newer assignment does not overwrite the newer Avatar")
    void assignmentReplayedAfterANewerOne() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        UUID a = images.confirmedJpeg(t);
        UUID b = images.confirmedJpeg(t);
        MockHttpServletResponse first = send(mvc, key(avatar(t, a), "avt25"));
        assertThat(send(mvc, avatar(t, b)).getStatus()).isEqualTo(200);
        MockHttpServletResponse replay = send(mvc, key(avatar(t, a), "avt25"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(jdbc.queryForObject("select avatar_image_id from users where email = ?", UUID.class, email))
                .isEqualTo(b);
    }
}
