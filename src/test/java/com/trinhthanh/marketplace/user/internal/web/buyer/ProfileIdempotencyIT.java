package com.trinhthanh.marketplace.user.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.response;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.seen;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.Objects;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The Idempotency-Key on the Profile rename: replay, and one display-name event. */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class ProfileIdempotencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;

    ProfileIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc) {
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
        MockHttpServletResponse first = response(mvc, keyed(rename(t, "First Name"), "pro21"));
        assertThat(response(mvc, rename(t, "Newer Name")).getStatus()).isEqualTo(200);
        MockHttpServletResponse replay = response(mvc, keyed(rename(t, "First Name"), "pro21"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(name(email)).isEqualTo("Newer Name");
    }

    @Test
    @DisplayName("NEV-08: a same-key rename sent twice publishes one display-name event")
    void sameKeyRenamePublishesOneEvent(ApplicationEvents applicationEvents) throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        MockHttpServletRequestBuilder request = keyed(rename(t, "Unique Event Name"), "nev08");
        response(mvc, request);
        response(mvc, request);
        // the event row is deleted once handled (completion-mode: delete), so count what was published instead
        long events = applicationEvents.stream(
                        com.trinhthanh.marketplace.identity.event.UserDisplayNameChangedEvent.class)
                .filter(event -> event.displayName().equals("Unique Event Name"))
                .count();
        assertThat(events).as("events published for one logical rename").isEqualTo(1);
    }
}
