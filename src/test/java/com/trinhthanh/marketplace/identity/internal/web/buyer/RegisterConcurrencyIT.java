package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.identity.event.UserRegisteredEvent;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Audit tests (auth-concurrency-audit): registration races and the event they publish. Covers REG-05/06/07/08/14/18,
 * EVT-P01/P04/P05/P13/P14/P16 and, through the real {@code notification} consumer, EVT-C20. Keys are not involved:
 * /api/v1/auth endpoints never replay (ADR draft-credential-endpoints-never-replay).
 */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class RegisterConcurrencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;

    RegisterConcurrencyIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
    }

    private int register(String email, String password, String name) throws Exception {
        return mvc.perform(post("/api/v1/auth/register")
                        .header("X-Client-Type", "mobile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s","displayName":"%s"}""".formatted(email, password, name)))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private void awaitDelivered() {
        Awaitility.await()
                .atMost(Duration.ofSeconds(15))
                .until(() -> IdentityDb.count(jdbc, "select count(*) from event_publication") == 0);
    }

    @Test
    @DisplayName(
            "REG-05/06/07/08/18, EVT-P04: six registrations of one email with different passwords and names create exactly one account")
    void sameEmailCreatesOneAccount(ApplicationEvents events) throws Exception {
        // given
        String email = AuthSupport.newEmail();
        List<Callable<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String suffix = Integer.toString(i);
            // alternate the casing: the email is normalised, so these are the same account
            String sent = i % 2 == 0 ? email : email.toUpperCase(java.util.Locale.ROOT);
            calls.add(() -> register(sent, "password number " + suffix + " long enough", "Name " + suffix));
        }

        // when
        List<Integer> statuses = RaceSupport.raceAll(calls);

        // then one 201, the rest 409, one User, one BUYER role, one Session, one initial token, one event
        assertThat(statuses.stream().filter(s -> s == 201).count()).isEqualTo(1);
        assertThat(statuses.stream().filter(s -> s == 409).count()).isEqualTo(5);
        assertThat(IdentityDb.count(jdbc, "select count(*) from users where email = ?", email))
                .isEqualTo(1);
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from user_roles r join users u on u.id = r.user_id where u.email = ? and r.role = 'BUYER'",
                        email))
                .isEqualTo(1);
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from sessions s join users u on u.id = s.user_id where u.email = ?",
                        email))
                .isEqualTo(1);
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from refresh_tokens t join sessions s on s.id = t.session_id join users u on u.id = s.user_id where u.email = ?",
                        email))
                .isEqualTo(1);
        assertThat(events.stream(UserRegisteredEvent.class)
                        .filter(e -> e.email().equals(email))
                        .count())
                .isEqualTo(1);
        awaitDelivered();
        assertThat(IdentityDb.count(jdbc, "select count(*) from recipients where email = ?", email))
                .isEqualTo(1);
    }

    @Test
    @DisplayName(
            "REG-14, EVT-P13/14/16, EVT-C20: concurrent registrations of different emails stay independent and each event carries its own User")
    void differentEmailsStayIndependent(ApplicationEvents events) throws Exception {
        // given
        List<String> emails = new ArrayList<>();
        List<Callable<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            String email = AuthSupport.newEmail();
            String name = "Person " + i;
            emails.add(email);
            calls.add(() -> register(email, AuthSupport.PASSWORD, name));
        }

        // when
        List<Integer> statuses = RaceSupport.raceAll(calls);

        // then
        assertThat(statuses).containsOnly(201);
        for (int i = 0; i < emails.size(); i++) {
            String email = emails.get(i);
            var matching = events.stream(UserRegisteredEvent.class)
                    .filter(e -> e.email().equals(email))
                    .toList();
            assertThat(matching).hasSize(1);
            assertThat(matching.get(0).displayName()).isEqualTo("Person " + i);
            assertThat(matching.get(0).toString()).doesNotContain(AuthSupport.PASSWORD);
            assertThat(IdentityDb.count(
                            jdbc,
                            "select count(*) from sessions s join users u on u.id = s.user_id where u.email = ?",
                            email))
                    .isEqualTo(1);
        }
        awaitDelivered();
        for (int i = 0; i < emails.size(); i++) {
            assertThat(jdbc.queryForObject(
                            "select display_name from recipients where email = ?", String.class, emails.get(i)))
                    .isEqualTo("Person " + i);
        }
    }

    @Test
    @DisplayName("EVT-P05: a refused registration publishes no event and leaves no row")
    void refusedRegistrationLeavesNothing(ApplicationEvents events) throws Exception {
        // given a taken email
        String email = AuthSupport.newEmail();
        assertThat(register(email, AuthSupport.PASSWORD, "First")).isEqualTo(201);
        long before = events.stream(UserRegisteredEvent.class).count();

        // when
        assertThat(register(email, AuthSupport.PASSWORD, "Second")).isEqualTo(409);

        // then
        assertThat(events.stream(UserRegisteredEvent.class).count()).isEqualTo(before);
        assertThat(IdentityDb.count(jdbc, "select count(*) from users where email = ?", email))
                .isEqualTo(1);
    }
}
