package com.trinhthanh.marketplace.idempotencytarget;

import static com.trinhthanh.marketplace.idempotencytarget.Targets.key;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.seen;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.send;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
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

/** Idempotency-Key target, Profile (PRO-21, NEV-08). A PUT takes no key (concurrency.md L24): MISSING_CAPABILITY. */
@Tag("idempotency-target")
@IntegrationTest
@AutoConfigureMockMvc
class ProfileIdempotencyTargetIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;

    ProfileIdempotencyTargetIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
    }

    private static MockHttpServletRequestBuilder rename(Tokens t, String name) {
        return put("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, t.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"displayName":"%s"}""".formatted(name));
    }

    private String name(String email) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select display_name from users where email = ?", String.class, email));
    }

    @Test
    @DisplayName("PRO-21: a same-key rename replayed after a newer rename does not restore the old name")
    void renameReplayedAfterANewerRename() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        MockHttpServletResponse first = send(mvc, key(rename(t, "First Name"), "pro21"));
        assertThat(send(mvc, rename(t, "Newer Name")).getStatus()).isEqualTo(200);
        MockHttpServletResponse replay = send(mvc, key(rename(t, "First Name"), "pro21"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(name(email)).isEqualTo("Newer Name");
    }

    @Test
    @DisplayName("NEV-08: a same-key rename sent twice publishes one display-name event")
    void sameKeyRenamePublishesOneEvent() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        MockHttpServletRequestBuilder request = key(rename(t, "Unique Event Name"), "nev08");
        send(mvc, request);
        send(mvc, request);
        // a published event is kept until every listener has handled it, then deleted: count both states
        Integer events = jdbc.queryForObject(
                "select count(*) from event_publication where serialized_event like '%Unique Event Name%'",
                Integer.class);
        Integer handled = jdbc.queryForObject(
                "select count(*) from event_publication where serialized_event like '%Unique Event Name%' and completion_date is not null",
                Integer.class);
        assertThat(Objects.requireNonNull(events))
                .as("events recorded for one logical rename")
                .isEqualTo(1);
        assertThat(handled).isNotNull();
    }
}
