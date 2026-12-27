package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Two starts at once: the one-row-per-User upsert leaves one row, never a mix of the two requests. */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeStartRaceIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final IdentityDb db;

    EmailChangeStartRaceIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.db = new IdentityDb(jdbc);
    }

    private Callable<Integer> startTo(Tokens caller, String address) {
        return () -> mvc.perform(start(caller, address, AuthSupport.PASSWORD))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @Test
    @DisplayName("Two starts released together leave one row, holding one request's address and code")
    void parallelStartsLeaveOneRow() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String a = AuthSupport.newEmail();
        String b = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);

        // when
        List<Integer> statuses = RaceSupport.raceAll(List.of(startTo(caller, a), startTo(caller, b)));

        // then
        assertThat(statuses).containsExactly(202, 202);
        String codeA = mail.awaitTo(a).verificationCode();
        String codeB = mail.awaitTo(b).verificationCode();
        assertThat(db.emailChangeRows(email)).isEqualTo(1);
        String winner = java.util.Objects.requireNonNull(db.emailChangePendingAddress(email));
        assertThat(winner).isIn(a, b);
        // the stored code is the winner's: its code switches to its address, and the loser's is refused
        String winnersCode = winner.equals(a) ? codeA : codeB;
        String losersCode = winner.equals(a) ? codeB : codeA;
        if (!winnersCode.equals(losersCode)) {
            mvc.perform(prove(caller, losersCode)).andExpect(status().isUnprocessableContent());
        }
        mvc.perform(prove(caller, winnersCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(winner));
    }
}
