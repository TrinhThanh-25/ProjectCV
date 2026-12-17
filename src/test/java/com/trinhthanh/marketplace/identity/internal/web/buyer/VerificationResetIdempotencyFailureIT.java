package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.NEW_PASSWORD;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthToken;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.status;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.verify;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.wrongCodeFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.trinhthanh.marketplace.platform.internal.repository.IdempotencyKeyRepository;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.VerifyResetDb;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Audit tests (verification-reset audit): the idempotency store failing to record a result (VTX-10, VTX-18). The only
 * seam is a spy on {@link IdempotencyKeyRepository#storeResponse}, which throws once; the endpoint, its transaction
 * and the database are real. The four endpoints do not use the store yet, so these tests fail today: they are
 * MISSING_TARGET_BEHAVIOUR. Once an endpoint stores its result, a failure to store it must not leave the business
 * mutation and the key record disagreeing: one logical operation stays one operation when the client retries.
 */
@IntegrationTest
@AutoConfigureMockMvc
class VerificationResetIdempotencyFailureIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final IdentityDb db;
    private final VerifyResetDb rows;

    @MockitoSpyBean
    IdempotencyKeyRepository keys;

    VerificationResetIdempotencyFailureIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.db = new IdentityDb(jdbc);
        this.rows = new VerifyResetDb(jdbc);
    }

    @AfterEach
    void restoreTheStore() {
        Mockito.reset(keys);
    }

    private void failToStoreTheResult() {
        doThrow(new DataAccessResourceFailureException("injected")).when(keys).storeResponse(any(), any(), any());
    }

    private int login(String email, String password) throws Exception {
        return status(mvc, AuthSupport.loginRequest(email, password, true));
    }

    @Test
    @DisplayName(
            "VTX-10: a wrong code whose result cannot be stored fails visibly, and the retry with its key is still one attempt")
    void wrongCodeWhoseResultCannotBeStoredIsOneAttempt() throws Exception {
        // given a User with a code, and a store that fails to record the result
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String wrong = wrongCodeFor(nthCode(mail, email, 1));
        failToStoreTheResult();

        // when the keyed wrong code is sent
        int failed = status(mvc, keyed(verify(caller, wrong), "vtx-10"));

        // then the failure is reported as one, not as a completed answer
        assertThat(failed).as("a result that could not be recorded").isGreaterThanOrEqualTo(500);

        // and when the store works again and the client retries with the same key
        Mockito.reset(keys);
        assertThat(status(mvc, keyed(verify(caller, wrong), "vtx-10"))).isEqualTo(422);

        // then the one logical operation counted one attempt, whichever way the first try was rolled
        assertThat(db.verificationAttempts(email)).isEqualTo(1);
    }

    @Test
    @DisplayName(
            "VTX-18: a Reset submit whose result cannot be stored rolls the whole reset back, and the retry with its key succeeds")
    void resetWhoseResultCannotBeStoredRollsBack() throws Exception {
        // given a User with a Session and a Reset link, and a store that fails to record the result
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
        String token = nthToken(mail, email, 1);
        failToStoreTheResult();

        // when the keyed submit is sent
        int failed = status(mvc, keyed(AuthSupport.resetSubmit(token, NEW_PASSWORD), "vtx-18"));

        // then it fails and nothing of the reset is left: old password, live token, live Session
        assertThat(failed).isGreaterThanOrEqualTo(500);
        assertThat(login(email, AuthSupport.PASSWORD)).isEqualTo(200);
        assertThat(rows.resetRows(email)).isEqualTo(1);
        assertThat(rows.activeSessions(email)).isGreaterThanOrEqualTo(1);

        // and when the store works again, the retry with the same key does the reset
        Mockito.reset(keys);
        assertThat(status(mvc, keyed(AuthSupport.resetSubmit(token, NEW_PASSWORD), "vtx-18")))
                .isEqualTo(204);
        assertThat(login(email, NEW_PASSWORD)).isEqualTo(200);
    }
}
