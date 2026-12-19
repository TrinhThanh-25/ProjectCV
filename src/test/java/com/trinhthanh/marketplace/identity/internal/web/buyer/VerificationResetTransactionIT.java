package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.NEW_PASSWORD;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthToken;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.requestCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.settleResetMails;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.settleVerificationMails;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.status;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.verify;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.wrongCodeFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

import com.trinhthanh.marketplace.identity.event.EmailVerificationRequestedEvent;
import com.trinhthanh.marketplace.identity.event.PasswordResetRequestedEvent;
import com.trinhthanh.marketplace.identity.internal.repository.EmailVerificationCodeRepository;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminBootstrapService;
import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VerifyResetDb;
import java.time.Duration;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.modulith.events.core.EventPublicationRepository;
import org.springframework.modulith.events.core.TargetEventPublication;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Audit tests (verification-reset audit): failure injection inside the multi-step writes of Email verification and
 * Password reset. The spies only throw (a repository spy cannot run its real method) at one call; the services, their
 * transaction boundaries and the database are real. Covers VTX-01..06, 08, 09, 11..17, 19, 21, 22 and the "a rolled
 * back operation is not a completed one" rows EVR-11, EVS-15, PRR-14, PRS-14 (a same-key retry after a failure runs
 * for real: these pass today because the header is ignored, and must keep passing once keys are stored).
 * VTX-07 was dropped from the audit by decision, VTX-10/18 (failing to store the idempotency result) are in
 * {@code VerificationResetIdempotencyFailureIT}, VTX-20 is in {@code RecipientDirectoryFailureIT}.
 */
@IntegrationTest
@AutoConfigureMockMvc
class VerificationResetTransactionIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final FailedEventPublications failed;
    private final TestClock clock;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final VerifyResetDb rows;

    @MockitoSpyBean
    EmailVerificationCodeRepository codes;

    @MockitoSpyBean
    UserRepository users;

    @MockitoSpyBean
    AdminBootstrapService adminBootstrap;

    @MockitoSpyBean
    SessionService sessions;

    @MockitoSpyBean
    EventPublicationRepository eventPublications;

    VerificationResetTransactionIT(
            MockMvc mvc, RecordingMailSender mail, FailedEventPublications failed, JdbcTemplate jdbc, TestClock clock) {
        this.clock = clock;
        this.mvc = mvc;
        this.mail = mail;
        this.failed = failed;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.rows = new VerifyResetDb(jdbc);
    }

    private static DataAccessResourceFailureException boom() {
        return new DataAccessResourceFailureException("injected");
    }

    /** Makes publishing {@code event} fail: the transaction that stored its credential must roll back. */
    private void failPublicationOf(Class<?> event) {
        doAnswer(call -> {
                    if (event.isInstance(
                            call.<TargetEventPublication>getArgument(0).getEvent())) {
                        throw boom();
                    }
                    return call.callRealMethod();
                })
                .when(eventPublications)
                .create(any());
    }

    private void restoreRealBehaviour() {
        Mockito.reset(codes, users, adminBootstrap, sessions, eventPublications);
    }

    private record Account(String email, Tokens tokens, String firstCode) {}

    private Account account() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        return new Account(email, tokens, nthCode(mail, email, 1));
    }

    private int login(String email, String password) throws Exception {
        return status(mvc, AuthSupport.loginRequest(email, password, true));
    }

    // ---------------------------------------------------------------- registration

    @Test
    @DisplayName("VTX-01: a failure storing the first Verification code rolls the whole registration back")
    void registrationFailingOnTheCodeLeavesNothing() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        doThrow(boom()).when(codes).upsert(any(), any(), any(), any(), any());

        // when
        int status = status(mvc, AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true));

        // then no account, code, Session, publication or email exists
        assertThat(status).isEqualTo(500);
        assertNothingRegistered(email);
    }

    @Test
    @DisplayName(
            "VTX-02, XFC-44: a failure storing the Verification event's publication rolls the whole registration back")
    void registrationFailingOnThePublicationLeavesNothing() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        failPublicationOf(EmailVerificationRequestedEvent.class);

        // when
        int status = status(mvc, AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true));

        // then
        assertThat(status).isEqualTo(500);
        assertNothingRegistered(email);
    }

    private void assertNothingRegistered(String email) {
        assertThat(rows.count("select count(*) from users where email = ?", email))
                .isZero();
        assertThat(rows.count("select count(*) from email_verification_codes")).isZero();
        assertThat(rows.count("select count(*) from sessions")).isZero();
        assertThat(rows.publications()).isZero();
        assertThat(rows.count("select count(*) from recipients where email = ?", email))
                .isZero();
        settleVerificationMails(mail, email, 0);
    }

    // ---------------------------------------------------------------- verification code request

    @Test
    @DisplayName("VTX-03: a resend whose event cannot be published keeps the old code, usable, and sends nothing")
    void resendFailingOnThePublicationKeepsTheOldCode() throws Exception {
        // given
        Account a = account();
        String hash = db.verificationCodeHash(a.email());
        failPublicationOf(EmailVerificationRequestedEvent.class);

        // when
        int failedResend = status(mvc, requestCode(a.tokens()));
        restoreRealBehaviour();

        // then the replacement rolled back
        assertThat(failedResend).isEqualTo(500);
        assertThat(db.verificationCodeHash(a.email())).isEqualTo(hash);
        assertThat(db.verificationAttempts(a.email())).isZero();
        settleVerificationMails(mail, a.email(), 1);
        assertThat(status(mvc, verify(a.tokens(), a.firstCode()))).isEqualTo(204);
    }

    @Test
    @DisplayName("VTX-04: a resend that inserted the first code row and then failed to publish leaves no row")
    void resendFailingAfterAnInsertLeavesNoRow() throws Exception {
        // given a User with no code row
        Account a = account();
        jdbc.update("delete from email_verification_codes where user_id = ?::uuid", db.userId(a.email()));
        failPublicationOf(EmailVerificationRequestedEvent.class);

        // when
        int failedResend = status(mvc, requestCode(a.tokens()));

        // then
        assertThat(failedResend).isEqualTo(500);
        assertThat(rows.codeRows(a.email())).isZero();
    }

    // ---------------------------------------------------------------- verification

    @Test
    @DisplayName(
            "VTX-05/21: a failure after the attempt was counted and the code consumed rolls both back; a retry succeeds")
    void verificationFailingLateRollsBackTheAttempt() throws Exception {
        // given a failure right after the email was marked verified (the attempt and the code deletion came before)
        Account a = account();
        String hash = db.verificationCodeHash(a.email());
        doThrow(boom()).when(adminBootstrap).grantIfListed(any());

        // when the correct code is submitted
        int failedVerify = status(mvc, verify(a.tokens(), a.firstCode()));
        restoreRealBehaviour();

        // then no attempt, deletion or verification stayed
        assertThat(failedVerify).isEqualTo(500);
        assertThat(db.verificationAttempts(a.email())).isZero();
        assertThat(db.verificationCodeHash(a.email())).isEqualTo(hash);
        assertThat(rows.verifiedAt(a.email())).isNull();
        assertThat(status(mvc, verify(a.tokens(), a.firstCode()))).isEqualTo(204);
    }

    @Test
    @DisplayName("VTX-06: a failure marking the email verified, after the code row was deleted, restores the code row")
    void verificationFailingOnTheVerifiedMarkRestoresTheCode() throws Exception {
        // given
        Account a = account();
        String hash = db.verificationCodeHash(a.email());
        doThrow(boom()).when(users).markEmailVerified(any(), any());

        // when
        int failedVerify = status(mvc, verify(a.tokens(), a.firstCode()));
        restoreRealBehaviour();

        // then
        assertThat(failedVerify).isEqualTo(500);
        assertThat(db.verificationCodeHash(a.email())).isEqualTo(hash);
        assertThat(db.verificationAttempts(a.email())).isZero();
        assertThat(status(mvc, verify(a.tokens(), a.firstCode()))).isEqualTo(204);
    }

    @Test
    @DisplayName("VTX-08/09: a wrong code is a business error whose counted attempt is kept, up to the burn")
    void wrongCodeKeepsItsAttemptEvenThoughTheResponseIsAnError() throws Exception {
        // given
        Account a = account();
        String wrong = wrongCodeFor(a.firstCode());

        // when
        assertThat(status(mvc, verify(a.tokens(), wrong))).isEqualTo(422);

        // then the attempt survived the 422
        assertThat(db.verificationAttempts(a.email())).isEqualTo(1);
        for (int i = 0; i < 4; i++) {
            assertThat(status(mvc, verify(a.tokens(), wrong))).isEqualTo(422);
        }
        assertThat(db.verificationAttempts(a.email())).isEqualTo(5);
        assertThat(rows.codeRows(a.email())).isEqualTo(1);
        assertThat(rows.verifiedAt(a.email())).isNull();
    }

    // ---------------------------------------------------------------- reset request

    @Test
    @DisplayName("VTX-11: a Reset request whose event cannot be published keeps the old token, usable")
    void resetRequestFailingOnThePublicationKeepsTheOldToken() throws Exception {
        // given a first token
        Account a = account();
        assertThat(status(mvc, AuthSupport.resetRequest(a.email()))).isEqualTo(202);
        String token = nthToken(mail, a.email(), 1);
        String hash = db.resetTokenHash(a.email());
        failPublicationOf(PasswordResetRequestedEvent.class);

        // when the replacement fails to publish
        int failedRequest = status(mvc, AuthSupport.resetRequest(a.email()));
        restoreRealBehaviour();

        // then the first token is still the stored one and still works
        assertThat(failedRequest).isEqualTo(500);
        assertThat(db.resetTokenHash(a.email())).isEqualTo(hash);
        settleResetMails(mail, a.email(), 1);
        assertThat(status(mvc, AuthSupport.resetSubmit(token, NEW_PASSWORD))).isEqualTo(204);
    }

    @Test
    @DisplayName("VTX-12: a Reset request that inserted the first token and then failed leaves no token")
    void resetRequestFailingAfterAnInsertLeavesNoToken() throws Exception {
        // given
        Account a = account();
        failPublicationOf(PasswordResetRequestedEvent.class);

        // when
        int failedRequest = status(mvc, AuthSupport.resetRequest(a.email()));

        // then
        assertThat(failedRequest).isEqualTo(500);
        assertThat(rows.resetRows(a.email())).isZero();
        settleResetMails(mail, a.email(), 0);
    }

    // ---------------------------------------------------------------- reset submit

    /** A reset that fails late must change nothing; then the same token still works (VTX-22). */
    private void assertResetRollsBack(Account a, String token, Runnable injectFailure) throws Exception {
        String hash = db.resetTokenHash(a.email());
        int failures = db.failedLogins(a.email());
        injectFailure.run();

        int failedReset = status(mvc, AuthSupport.resetSubmit(token, NEW_PASSWORD));
        restoreRealBehaviour();

        assertThat(failedReset).isEqualTo(500);
        assertThat(db.resetTokenHash(a.email())).as("the token was consumed").isEqualTo(hash);
        assertThat(db.failedLogins(a.email())).isEqualTo(failures);
        assertThat(rows.verifiedAt(a.email())).isNull();
        assertThat(rows.activeSessions(a.email())).isEqualTo(1);
        assertThat(status(mvc, AuthSupport.mobileRefresh(a.tokens().refreshToken())))
                .isEqualTo(200);
        // the password is still the old one, and the retry of the same token works
        assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(401);
        assertThat(status(mvc, AuthSupport.resetSubmit(token, NEW_PASSWORD))).isEqualTo(204);
        assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(200);
    }

    private Account accountWithTokenAndFailures() throws Exception {
        Account a = account();
        assertThat(login(a.email(), "not the password at all")).isEqualTo(401);
        assertThat(login(a.email(), "not the password at all")).isEqualTo(401);
        assertThat(status(mvc, AuthSupport.resetRequest(a.email()))).isEqualTo(202);
        return a;
    }

    @Test
    @DisplayName("VTX-13/22: a failure updating the password after the token was consumed gives the token back")
    void resetFailingOnThePasswordUpdate() throws Exception {
        Account a = accountWithTokenAndFailures();
        assertResetRollsBack(
                a,
                nthToken(mail, a.email(), 1),
                () -> doThrow(boom()).when(users).updatePasswordHashIfActive(any(), any(), any()));
    }

    @Test
    @DisplayName(
            "VTX-14: a failure clearing the failed-login count after the password was updated rolls the password back")
    void resetFailingOnTheFailureCounter() throws Exception {
        Account a = accountWithTokenAndFailures();
        assertResetRollsBack(
                a,
                nthToken(mail, a.email(), 1),
                () -> doThrow(boom()).when(users).resetFailedLogins(any(), any()));
    }

    @Test
    @DisplayName("VTX-15: a failure marking the email verified after the password was updated rolls the password back")
    void resetFailingOnTheVerifiedMark() throws Exception {
        Account a = accountWithTokenAndFailures();
        assertResetRollsBack(
                a,
                nthToken(mail, a.email(), 1),
                () -> doThrow(boom()).when(users).markEmailVerified(any(), any()));
    }

    @Test
    @DisplayName("VTX-16/17: a failure revoking the Sessions, after the revocation ran, rolls the whole reset back")
    void resetFailingOnTheSessionRevocation() throws Exception {
        Account a = accountWithTokenAndFailures();
        assertResetRollsBack(
                a,
                nthToken(mail, a.email(), 1),
                () -> doAnswer(MethodGate.throwAfterRealCall(boom()))
                        .when(sessions)
                        .revokeAll(any()));
    }

    // ---------------------------------------------------------------- a failed keyed operation is not a completed one

    @Test
    @DisplayName("EVR-11 (guard): a keyed resend that failed is retried for real with the same key")
    void failedKeyedResendIsNotReplayedAsASuccess() throws Exception {
        // given a keyed resend that fails and rolls back
        Account a = account();
        String hash = db.verificationCodeHash(a.email());
        failPublicationOf(EmailVerificationRequestedEvent.class);
        assertThat(status(mvc, keyed(requestCode(a.tokens()), "tx-evr"))).isEqualTo(500);
        restoreRealBehaviour();
        assertThat(db.verificationCodeHash(a.email())).isEqualTo(hash);

        // when the client retries with the same key
        int retry = status(mvc, keyed(requestCode(a.tokens()), "tx-evr"));

        // then it is executed: a new code is stored and emailed
        assertThat(retry).isEqualTo(202);
        assertThat(db.verificationCodeHash(a.email())).isNotEqualTo(hash);
        assertThat(status(mvc, verify(a.tokens(), nthCode(mail, a.email(), 2)))).isEqualTo(204);
    }

    @Test
    @DisplayName("EVS-15 (guard): a keyed verify that failed is retried for real with the same key")
    void failedKeyedVerifyIsNotReplayedAsASuccess() throws Exception {
        // given
        Account a = account();
        doThrow(boom()).when(adminBootstrap).grantIfListed(any());
        assertThat(status(mvc, keyed(verify(a.tokens(), a.firstCode()), "tx-evs")))
                .isEqualTo(500);
        restoreRealBehaviour();
        assertThat(rows.verifiedAt(a.email())).isNull();

        // when / then
        assertThat(status(mvc, keyed(verify(a.tokens(), a.firstCode()), "tx-evs")))
                .isEqualTo(204);
        assertThat(rows.verifiedAt(a.email())).isNotNull();
    }

    @Test
    @DisplayName("PRR-14 (guard): a keyed Reset request that failed is retried for real with the same key")
    void failedKeyedResetRequestIsNotReplayedAsASuccess() throws Exception {
        // given
        Account a = account();
        failPublicationOf(PasswordResetRequestedEvent.class);
        assertThat(status(mvc, keyed(AuthSupport.resetRequest(a.email()), "tx-prr")))
                .isEqualTo(500);
        restoreRealBehaviour();
        assertThat(rows.resetRows(a.email())).isZero();

        // when / then
        assertThat(status(mvc, keyed(AuthSupport.resetRequest(a.email()), "tx-prr")))
                .isEqualTo(202);
        assertThat(status(mvc, AuthSupport.resetSubmit(nthToken(mail, a.email(), 1), NEW_PASSWORD)))
                .isEqualTo(204);
    }

    @Test
    @DisplayName("PRS-14 (guard): a keyed Reset submit that failed leaves its token usable and is retried for real")
    void failedKeyedResetSubmitIsNotReplayedAsASuccess() throws Exception {
        // given
        Account a = account();
        assertThat(status(mvc, AuthSupport.resetRequest(a.email()))).isEqualTo(202);
        String token = nthToken(mail, a.email(), 1);
        doThrow(boom()).when(users).markEmailVerified(any(), any());
        assertThat(status(mvc, keyed(AuthSupport.resetSubmit(token, NEW_PASSWORD), "tx-prs")))
                .isEqualTo(500);
        restoreRealBehaviour();

        // when / then
        assertThat(status(mvc, keyed(AuthSupport.resetSubmit(token, NEW_PASSWORD), "tx-prs")))
                .isEqualTo(204);
        assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(200);
    }

    // ---------------------------------------------------------------- SMTP after commit

    @Test
    @DisplayName(
            "VTX-19: the mail server failing after the resend committed leaves the new code stored, and the publication retries")
    void smtpFailureAfterTheProducerCommitted() throws Exception {
        // given the mail server is down
        Account a = account();
        String oldHash = db.verificationCodeHash(a.email());
        mail.failSends(true);
        try {
            // when the User asks for a new code
            assertThat(status(mvc, requestCode(a.tokens()))).isEqualTo(202);
            Awaitility.await()
                    .atMost(Duration.ofSeconds(10))
                    .until(() -> rows.incompletePublicationsLike(a.email()) == 1);

            // then the new code is committed even though no email left
            assertThat(db.verificationCodeHash(a.email())).isNotEqualTo(oldHash);
            assertThat(mail.sentTo(a.email())).hasSize(1);
        } finally {
            mail.failSends(false);
        }

        // when the publication is retried
        jdbc.update(
                "update event_publication set status = 'FAILED' where completion_date is null and serialized_event like ?",
                "%" + a.email() + "%");
        // resubmission skips publications younger than its minimum age, so time moves on (as in
        // VerificationEmailServiceIT)
        clock.advance(Duration.ofHours(1));
        failed.resubmit(ResubmissionOptions.defaults()
                .withMinAge(Duration.ZERO)
                .withFilter(publication -> publication.getEvent() instanceof EmailVerificationRequestedEvent e
                        && e.email().equals(a.email())));

        // then the committed code (not a new one) is emailed
        String newHash = db.verificationCodeHash(a.email());
        assertThat(nthCode(mail, a.email(), 2)).matches("\\d{6}");
        assertThat(db.verificationCodeHash(a.email())).isEqualTo(newHash);
    }
}
