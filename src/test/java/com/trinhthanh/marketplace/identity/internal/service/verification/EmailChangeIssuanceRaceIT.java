package com.trinhthanh.marketplace.identity.internal.service.verification;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.wrongCodeFor;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.status;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit, EMC-50/62/64 (P0): an older Email change operation acting on the one-row-per-User Pending
 * email after a newer issuance replaced it. An older request is parked at a chosen point, a newer start commits, then
 * the older one resumes (profile spec: attempts belong to the issuance they were made against; a cleanup deletes only
 * its own row).
 */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeIssuanceRaceIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final RecordingMailSender mail;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private @Nullable MethodGate gate;

    @MockitoSpyBean
    VerificationCodes verificationCodes;

    @MockitoSpyBean
    EmailChangeWriter emailChangeCodes;

    EmailChangeIssuanceRaceIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.mail = mail;
    }

    @AfterEach
    void stopWorkers() {
        if (gate != null) {
            gate.release();
        }
        pool.shutdownNow();
    }

    @Test
    @DisplayName(
            "EMC-50/64: a wrong code typed against the old issuance counts as an attempt on the newer one (decided)")
    void staleWrongAttemptDoesNotCountAgainstTheNewIssuance() throws Exception {
        // given a Pending email A and a wrong code parked after it was compared with A's row
        String email = AuthSupport.newEmail();
        String a = AuthSupport.newEmail();
        String b = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        assertThat(status(mvc, start(caller, a, AuthSupport.PASSWORD))).isEqualTo(202);
        String codeA = mail.awaitTo(a).verificationCode();
        MethodGate parked = MethodGate.pauseAfter(MethodGate.calledFrom("EmailChangeWriter"));
        gate = parked;
        doAnswer(parked.answer()).when(verificationCodes).matches(any(), any());
        Future<Integer> stale = pool.submit(() -> status(mvc, prove(caller, wrongCodeFor(codeA))));
        parked.awaitParked();

        // when a newer start replaces the Pending email with B, then the stale attempt resumes
        assertThat(status(mvc, start(caller, b, AuthSupport.PASSWORD))).isEqualTo(202);
        parked.release();
        assertThat(stale.get(30, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(400);

        // then the stale wrong attempt counts like any other (decided 2026-12-19), and B's own code still works
        assertThat(db.emailChangePendingAddress(email)).isEqualTo(b);
        assertThat(db.emailChangeAttempts(email))
                .as("a stale attempt is counted like any other")
                .isEqualTo(1);
        String codeB = mail.awaitTo(b).verificationCode();
        assertThat(status(mvc, prove(caller, codeB))).isEqualTo(200);
    }

    @Test
    @DisplayName(
            "EMC-62: the cleanup of a proof that hit the email unique key deletes only its own row, not a newer issuance")
    void failedProofCleanupKeepsANewerIssuance() throws Exception {
        // given a Pending email T, which another account registers before the proof
        String email = AuthSupport.newEmail();
        String taken = AuthSupport.newEmail();
        String b = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        assertThat(status(mvc, start(caller, taken, AuthSupport.PASSWORD))).isEqualTo(202);
        String codeT = mail.awaitTo(taken).verificationCode();
        AuthSupport.register(mvc, taken, true);

        // and the proof's cleanup is parked just before it deletes
        MethodGate parked = MethodGate.pauseBefore(call -> true);
        gate = parked;
        doAnswer(parked.answer()).when(emailChangeCodes).discard(any());
        Future<Integer> proof = pool.submit(() -> status(mvc, prove(caller, codeT)));
        parked.awaitParked();

        // when a newer start to B commits, then the cleanup resumes
        assertThat(status(mvc, start(caller, b, AuthSupport.PASSWORD))).isEqualTo(202);
        parked.release();
        assertThat(proof.get(30, TimeUnit.SECONDS)).isEqualTo(409);

        // then B's Pending email survived and its code switches the email
        assertThat(db.emailChangeRows(email)).as("rows after the cleanup").isEqualTo(1);
        assertThat(db.emailChangePendingAddress(email)).isEqualTo(b);
        String codeB = mail.awaitTo(b).verificationCode();
        assertThat(status(mvc, prove(caller, codeB))).isEqualTo(200);
    }
}
