package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.me;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.identity.event.UserEmailChangedEvent;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Proofs against each other: the switch happens once, and the unique email lets only one User have the address. */
@IntegrationTest
@AutoConfigureMockMvc
@Import(EmailChangeProveRaceIT.Collector.class)
class EmailChangeProveRaceIT {

    /** Collects the events published on any thread, which {@code @RecordApplicationEvents} does not do. */
    @TestConfiguration
    static class Collector {
        static final List<UserEmailChangedEvent> EVENTS = new CopyOnWriteArrayList<>();

        @EventListener
        void collect(UserEmailChangedEvent event) {
            EVENTS.add(event);
        }
    }

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final IdentityDb db;

    EmailChangeProveRaceIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.db = new IdentityDb(jdbc);
    }

    @BeforeEach
    void clearEvents() {
        Collector.EVENTS.clear();
    }

    private static String bodyOf(MvcResult result) {
        try {
            return result.getResponse().getContentAsString();
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private Callable<MvcResult> proof(Tokens caller, String code) {
        return () -> mvc.perform(prove(caller, code)).andReturn();
    }

    @Test
    @DisplayName("Two proofs of one code released together both return 200 with the same body, and publish one event")
    void sameCodeProvedTwiceSwitchesOnce() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();

        // when
        List<MvcResult> results = RaceSupport.raceAll(List.of(proof(caller, code), proof(caller, code)));

        // then
        assertThat(results.stream()
                        .map(r -> r.getResponse().getStatus() + " " + bodyOf(r))
                        .toList())
                .allMatch(s -> s.startsWith("200 "));
        assertThat(results.get(0).getResponse().getContentAsString())
                .isEqualTo(results.get(1).getResponse().getContentAsString());
        assertThat(Collector.EVENTS).hasSize(1);
        mvc.perform(me(caller)).andExpect(jsonPath("$.email").value(next));
    }

    @Test
    @DisplayName("Two Users hold the same Pending email and prove together: one switches, the other gets 409")
    void twoUsersProveTheSameAddress() throws Exception {
        // given
        String address = AuthSupport.newEmail();
        String emailA = AuthSupport.newEmail();
        String emailB = AuthSupport.newEmail();
        Tokens a = AuthSupport.register(mvc, emailA, true);
        Tokens b = AuthSupport.register(mvc, emailB, true);
        mvc.perform(start(a, address, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String codeA = mail.awaitTo(address).verificationCode();
        mvc.perform(start(b, address, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        org.awaitility.Awaitility.await().until(() -> mail.sentTo(address).size() == 2);
        String codeB = mail.sentTo(address).get(1).verificationCode();

        // when
        List<MvcResult> results = RaceSupport.raceAll(List.of(proof(a, codeA), proof(b, codeB)));

        // then
        List<Integer> statuses =
                results.stream().map(r -> r.getResponse().getStatus()).sorted().toList();
        assertThat(statuses).containsExactly(200, 409);
        MvcResult loser = results.get(0).getResponse().getStatus() == 409 ? results.get(0) : results.get(1);
        assertThat(loser.getResponse().getContentAsString()).contains("IDENTITY_EMAIL_TAKEN");
        boolean aWon = results.get(0).getResponse().getStatus() == 200;
        String loserEmail = aWon ? emailB : emailA;
        assertThat(db.emailChangeRows(loserEmail)).isZero();
        mvc.perform(me(aWon ? b : a))
                .andExpect(jsonPath("$.email").value(loserEmail))
                .andExpect(jsonPath("$.pendingEmail").doesNotExist());
        assertThat(Collector.EVENTS).hasSize(1);
    }
}
