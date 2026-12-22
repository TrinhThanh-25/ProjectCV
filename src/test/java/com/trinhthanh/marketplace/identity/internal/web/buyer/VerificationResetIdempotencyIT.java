package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.NEW_PASSWORD;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthToken;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.requestCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.response;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.settleResetMails;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.settleVerificationMails;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.status;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.verify;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.wrongCodeFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Audit tests (verification-reset audit): the target {@code Idempotency-Key} contract of the four endpoints whose
 * responses hold no secret: resend and verify (the caller is the scope) and Reset request and submit. The header is
 * ignored by the application today, so the tests of "a retry is one logical operation" fail: they are
 * MISSING_TARGET_BEHAVIOUR, not defects against an approved contract. Tests that pass today guard behaviour the target
 * must keep (a different key or user is an independent operation, no replay across scopes).
 * Covers EVR-01..12, EVS-01..14, PRR-01..13, PRS-01..15. The anonymous Reset endpoints are scoped by key and operation (decided; a server-issued anonymous identifier may replace it later). Unresolved policy (TTL, mandatory header, anonymous scope,
 * replay against an exhausted quota, replay after the credential expired) is asserted only as "no mutation".
 */
@IntegrationTest
@AutoConfigureMockMvc
class VerificationResetIdempotencyIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final TestClock clock;
    private final IdentityDb db;
    private final IdentityDb rows;

    VerificationResetIdempotencyIT(MockMvc mvc, RecordingMailSender mail, TestClock clock, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.clock = clock;
        this.db = new IdentityDb(jdbc);
        this.rows = new IdentityDb(jdbc);
    }

    private record Account(String email, Tokens tokens, String firstCode) {}

    private Account account() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        return new Account(email, tokens, nthCode(mail, email, 1));
    }

    private String requestToken(String email, int n) throws Exception {
        assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
        return nthToken(mail, email, n);
    }

    private int login(String email, String password) throws Exception {
        return status(mvc, AuthSupport.loginRequest(email, password, true));
    }

    // ---------------------------------------------------------------- resend (EVR)

    @Test
    @DisplayName("A blank key on a resend is 400 and issues no code")
    void blankKeyResendIs400() throws Exception {
        Account a = account();
        String committedHash = db.verificationCodeHash(a.email());

        MockHttpServletResponse r = response(mvc, requestCode(a.tokens()).header("Idempotency-Key", " "));

        assertThat(r.getStatus()).isEqualTo(400);
        assertThat(db.verificationCodeHash(a.email())).isEqualTo(committedHash);
    }

    @Test
    @DisplayName(
            "EVR-01/03/04/05: a resend retried with its key replays the first result: same response, same code, no second email")
    void sameKeyResendReplaysTheFirstResult() throws Exception {
        // given a first keyed resend whose response the client never saw
        Account a = account();
        MockHttpServletResponse first = response(mvc, keyed(requestCode(a.tokens()), "evr-1"));
        String committedHash = db.verificationCodeHash(a.email());

        // when the client retries with the same key
        MockHttpServletResponse retry = response(mvc, keyed(requestCode(a.tokens()), "evr-1"));

        // then it is the first result again: the committed code is not replaced and no second email goes out
        assertThat(first.getStatus()).isEqualTo(202);
        assertThat(retry.getStatus()).isEqualTo(202);
        assertThat(retry.getContentAsString()).isEqualTo(first.getContentAsString());
        assertThat(db.verificationCodeHash(a.email())).isEqualTo(committedHash);
        settleVerificationMails(mail, a.email(), 2);
    }

    @Test
    @DisplayName("EVR-02/03: many concurrent resends with one key are one logical operation: one code, one email")
    void concurrentSameKeyResendsAreOneOperation() throws Exception {
        // given
        Account a = account();

        // when six identical keyed requests arrive together
        List<Integer> statuses = RaceSupport.raceAll(6, () -> status(mvc, keyed(requestCode(a.tokens()), "evr-2")));

        // then none fails, and only one new code was generated and emailed
        assertThat(statuses).allSatisfy(s -> assertThat(s).isIn(202, 409));
        assertThat(statuses).contains(202);
        settleVerificationMails(mail, a.email(), 2);
    }

    @Test
    @DisplayName("EVR-06 (guard): two resends with different keys are two independent operations")
    void differentKeysAreIndependentResends() throws Exception {
        // given
        Account a = account();

        // when
        assertThat(status(mvc, keyed(requestCode(a.tokens()), "evr-6a"))).isEqualTo(202);
        assertThat(status(mvc, keyed(requestCode(a.tokens()), "evr-6b"))).isEqualTo(202);

        // then each sent its own email, and only the newest code works
        settleVerificationMails(mail, a.email(), 3);
        String newest = nthCode(mail, a.email(), 3);
        assertThat(status(mvc, verify(a.tokens(), newest))).isEqualTo(204);
    }

    @Test
    @DisplayName("EVR-07 (guard): the same key from two Users never shares a result")
    void sameKeyFromAnotherUserIsItsOwnResend() throws Exception {
        // given two Users
        Account a = account();
        Account b = account();

        // when both resend with one key
        assertThat(status(mvc, keyed(requestCode(a.tokens()), "evr-7"))).isEqualTo(202);
        assertThat(status(mvc, keyed(requestCode(b.tokens()), "evr-7"))).isEqualTo(202);

        // then each got their own new code, which verifies for them
        assertThat(status(mvc, verify(b.tokens(), nthCode(mail, b.email(), 2)))).isEqualTo(204);
        assertThat(status(mvc, verify(a.tokens(), nthCode(mail, a.email(), 2)))).isEqualTo(204);
    }

    @Test
    @DisplayName("EVR-08: replaying a resend after a newer code replaced it does not overwrite the current code")
    void replayDoesNotOverwriteANewerCode() throws Exception {
        // given a keyed resend, then a newer unkeyed one
        Account a = account();
        assertThat(status(mvc, keyed(requestCode(a.tokens()), "evr-8"))).isEqualTo(202);
        assertThat(status(mvc, requestCode(a.tokens()))).isEqualTo(202);
        String current = db.verificationCodeHash(a.email());

        // when the first one is retried
        response(mvc, keyed(requestCode(a.tokens()), "evr-8"));

        // then the newest code is still the stored one
        assertThat(db.verificationCodeHash(a.email())).isEqualTo(current);
        settleVerificationMails(mail, a.email(), 3);
    }

    @Test
    @DisplayName("EVR-09: replaying a resend after the email was verified generates no code")
    void replayAfterVerificationGeneratesNoCode() throws Exception {
        // given
        Account a = account();
        assertThat(status(mvc, keyed(requestCode(a.tokens()), "evr-9"))).isEqualTo(202);
        assertThat(status(mvc, verify(a.tokens(), nthCode(mail, a.email(), 2)))).isEqualTo(204);

        // when
        response(mvc, keyed(requestCode(a.tokens()), "evr-9"));

        // then (the replay status is a policy decision; the absence of a new code is not)
        assertThat(rows.codeRows(a.email())).isZero();
        settleVerificationMails(mail, a.email(), 2);
    }

    @Test
    @DisplayName("EVR-10: replaying a resend after its code expired does not extend the expiry or make a new code")
    void replayDoesNotExtendTheExpiry() throws Exception {
        // given
        Account a = account();
        assertThat(status(mvc, keyed(requestCode(a.tokens()), "evr-10"))).isEqualTo(202);
        var expiry = rows.codeExpiry(a.email());
        String hash = db.verificationCodeHash(a.email());
        clock.advance(Duration.ofMinutes(6));

        // when
        response(mvc, keyed(requestCode(a.tokens()), "evr-10"));

        // then
        assertThat(rows.codeExpiry(a.email())).isEqualTo(expiry);
        assertThat(db.verificationCodeHash(a.email())).isEqualTo(hash);
        settleVerificationMails(mail, a.email(), 2);
    }

    @Test
    @DisplayName("EVR-12 (guard): a replay needs the signed-in User: the same key without credentials is 401")
    void replayCannotBypassAuthentication() throws Exception {
        // given
        Account a = account();
        assertThat(status(mvc, keyed(requestCode(a.tokens()), "evr-12"))).isEqualTo(202);
        String hash = db.verificationCodeHash(a.email());

        // when / then
        assertThat(status(mvc, keyed(post("/api/v1/me/email-verification/code"), "evr-12")))
                .isEqualTo(401);
        assertThat(db.verificationCodeHash(a.email())).isEqualTo(hash);
    }

    // ---------------------------------------------------------------- verify (EVS)

    @Test
    @DisplayName("EVS-01/03/08: a verify retried with its key still succeeds and keeps the original verification time")
    void sameKeySuccessfulVerifyReplays() throws Exception {
        // given a verification whose response was lost
        Account a = account();
        assertThat(status(mvc, keyed(verify(a.tokens(), a.firstCode()), "evs-1")))
                .isEqualTo(204);
        var verifiedAt = rows.verifiedAt(a.email());

        // when it is retried a little later (inside the access token's life)
        clock.advance(Duration.ofMinutes(2));
        int retry = status(mvc, keyed(verify(a.tokens(), a.firstCode()), "evs-1"));

        // then
        assertThat(retry).isEqualTo(204);
        assertThat(rows.verifiedAt(a.email())).isEqualTo(verifiedAt);
        assertThat(rows.codeRows(a.email())).isZero();
    }

    @Test
    @DisplayName("EVS-04/09: a wrong code retried with its key counts one attempt and answers the same")
    void sequentialSameKeyWrongCodeCountsOnce() throws Exception {
        // given
        Account a = account();
        String wrong = wrongCodeFor(a.firstCode());

        // when the same keyed wrong code is sent twice
        MockHttpServletResponse first = response(mvc, keyed(verify(a.tokens(), wrong), "evs-4"));
        MockHttpServletResponse retry = response(mvc, keyed(verify(a.tokens(), wrong), "evs-4"));

        // then the second is the first's answer and the code has one attempt against it
        assertThat(first.getStatus()).isEqualTo(422);
        assertThat(retry.getStatus()).isEqualTo(422);
        assertThat(retry.getContentAsString()).isEqualTo(first.getContentAsString());
        assertThat(db.verificationAttempts(a.email())).isEqualTo(1);
    }

    @Test
    @DisplayName("EVS-05: concurrent wrong codes with one key count one attempt")
    void concurrentSameKeyWrongCodeCountsOnce() throws Exception {
        // given
        Account a = account();
        String wrong = wrongCodeFor(a.firstCode());

        // when
        RaceSupport.raceAll(5, () -> status(mvc, keyed(verify(a.tokens(), wrong), "evs-5")));

        // then
        assertThat(db.verificationAttempts(a.email())).isEqualTo(1);
    }

    @Test
    @DisplayName("EVS-06 (guard): wrong codes with different keys are independent attempts")
    void differentKeysCountSeparately() throws Exception {
        // given
        Account a = account();
        String wrong = wrongCodeFor(a.firstCode());

        // when
        status(mvc, keyed(verify(a.tokens(), wrong), "evs-6a"));
        status(mvc, keyed(verify(a.tokens(), wrong), "evs-6b"));

        // then
        assertThat(db.verificationAttempts(a.email())).isEqualTo(2);
    }

    @Test
    @DisplayName("EVS-07: the same key with another code is 422 IDEMPOTENCY_KEY_PAYLOAD_MISMATCH and counts no attempt")
    void sameKeyDifferentCodeIsAMismatch() throws Exception {
        // given
        Account a = account();
        String wrong = wrongCodeFor(a.firstCode());
        status(mvc, keyed(verify(a.tokens(), wrong), "evs-7"));
        String other = wrongCodeFor(wrong).equals(a.firstCode()) ? "111111" : wrongCodeFor(wrong);

        // when
        MockHttpServletResponse reused = response(mvc, keyed(verify(a.tokens(), other), "evs-7"));

        // then
        assertThat(reused.getStatus()).isEqualTo(422);
        assertThat((String) JsonPath.read(reused.getContentAsString(), "$.code"))
                .isEqualTo("IDEMPOTENCY_KEY_PAYLOAD_MISMATCH");
        assertThat(db.verificationAttempts(a.email())).isEqualTo(1);
    }

    @Test
    @DisplayName("EVS-11: retrying an old failed verify after a resend consumes no attempt of the new code")
    void oldFailedAttemptRetriedAfterAResendCountsNothing() throws Exception {
        // given a keyed wrong attempt, then a resend that gives the new code zero attempts
        Account a = account();
        String wrong = wrongCodeFor(a.firstCode());
        status(mvc, keyed(verify(a.tokens(), wrong), "evs-11"));
        assertThat(status(mvc, requestCode(a.tokens()))).isEqualTo(202);
        assertThat(db.verificationAttempts(a.email())).isZero();

        // when the old attempt is retried
        status(mvc, keyed(verify(a.tokens(), wrong), "evs-11"));

        // then the new code still has no attempt against it
        assertThat(db.verificationAttempts(a.email())).isZero();
    }

    @Test
    @DisplayName("EVS-12 (guard): a failed verify retried after a Password reset verified the email changes nothing")
    void replayAfterResetPerformsNoMutation() throws Exception {
        // given
        Account a = account();
        String wrong = wrongCodeFor(a.firstCode());
        status(mvc, keyed(verify(a.tokens(), wrong), "evs-12"));
        assertThat(status(mvc, AuthSupport.resetSubmit(requestToken(a.email(), 1), NEW_PASSWORD)))
                .isEqualTo(204);
        var verifiedAt = rows.verifiedAt(a.email());
        int attempts = db.verificationAttempts(a.email());

        // when
        status(mvc, keyed(verify(a.tokens(), wrong), "evs-12"));

        // then
        assertThat(rows.verifiedAt(a.email())).isEqualTo(verifiedAt);
        assertThat(db.verificationAttempts(a.email())).isEqualTo(attempts);
    }

    @Test
    @DisplayName("EVS-13 (guard): a retry after the code expired cannot bring it back or count an attempt")
    void replayCannotRestoreAnExpiredCode() throws Exception {
        // given
        Account a = account();
        String wrong = wrongCodeFor(a.firstCode());
        status(mvc, keyed(verify(a.tokens(), wrong), "evs-13"));
        var expiry = rows.codeExpiry(a.email());
        clock.advance(Duration.ofMinutes(6));

        // when
        status(mvc, keyed(verify(a.tokens(), wrong), "evs-13"));

        // then
        assertThat(rows.codeExpiry(a.email())).isEqualTo(expiry);
        assertThat(db.verificationAttempts(a.email())).isEqualTo(1);
    }

    @Test
    @DisplayName("EVS-14 (guard): the same key and code from another User is that User's own attempt")
    void verifyReplayIsIsolatedAcrossUsers() throws Exception {
        // given
        Account a = account();
        Account b = account();

        // when
        status(mvc, keyed(verify(a.tokens(), wrongCodeFor(a.firstCode())), "evs-14"));
        status(mvc, keyed(verify(b.tokens(), wrongCodeFor(a.firstCode())), "evs-14"));

        // then each User has exactly the one attempt they made
        assertThat(db.verificationAttempts(a.email())).isEqualTo(1);
        assertThat(db.verificationAttempts(b.email())).isEqualTo(1);
    }

    // ---------------------------------------------------------------- Reset request (PRR)

    @Test
    @DisplayName(
            "PRR-01/07/08: a Reset request retried with its key keeps the committed token and sends no second email")
    void sameKeyResetRequestKeepsTheCommittedToken() throws Exception {
        // given
        Account a = account();
        assertThat(status(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-1")))
                .isEqualTo(202);
        String token = nthToken(mail, a.email(), 1);
        String hash = db.resetTokenHash(a.email());

        // when
        assertThat(status(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-1")))
                .isEqualTo(202);

        // then
        assertThat(db.resetTokenHash(a.email())).isEqualTo(hash);
        settleResetMails(mail, a.email(), 1);
        assertThat(status(mvc, AuthSupport.resetSubmit(token, NEW_PASSWORD))).isEqualTo(204);
    }

    @Test
    @DisplayName("PRR-02/03: concurrent Reset requests with one key make one token and one email")
    void concurrentSameKeyResetRequestsAreOneOperation() throws Exception {
        // given
        Account a = account();

        // when
        List<Integer> statuses =
                RaceSupport.raceAll(6, () -> status(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-2")));

        // then
        assertThat(statuses).allSatisfy(s -> assertThat(s).isIn(202, 409));
        settleResetMails(mail, a.email(), 1);
    }

    @Test
    @DisplayName("PRR-06 (guard): Reset requests with different keys are independent: only the newest token works")
    void differentKeysAreIndependentResetRequests() throws Exception {
        // given
        Account a = account();

        // when
        status(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-6a"));
        status(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-6b"));

        // then
        settleResetMails(mail, a.email(), 2);
        assertThat(status(mvc, AuthSupport.resetSubmit(nthToken(mail, a.email(), 1), NEW_PASSWORD)))
                .isEqualTo(422);
        assertThat(status(mvc, AuthSupport.resetSubmit(nthToken(mail, a.email(), 2), NEW_PASSWORD)))
                .isEqualTo(204);
    }

    @Test
    @DisplayName("PRR-09: replaying a Reset request after its token was used makes no new token")
    void replayAfterConsumptionMakesNoToken() throws Exception {
        // given
        Account a = account();
        status(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-9"));
        assertThat(status(mvc, AuthSupport.resetSubmit(nthToken(mail, a.email(), 1), NEW_PASSWORD)))
                .isEqualTo(204);

        // when
        status(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-9"));

        // then
        assertThat(rows.resetRows(a.email())).isZero();
        settleResetMails(mail, a.email(), 1);
    }

    @Test
    @DisplayName("PRR-10: replaying a Reset request later does not extend the token's expiry")
    void replayDoesNotExtendTheTokenExpiry() throws Exception {
        // given
        Account a = account();
        status(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-10"));
        var expiry = rows.resetExpiry(a.email());
        clock.advance(Duration.ofMinutes(10));

        // when
        status(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-10"));

        // then
        assertThat(rows.resetExpiry(a.email())).isEqualTo(expiry);
    }

    @Test
    @DisplayName("PRR-11: replaying a Reset request does not overwrite a newer token")
    void replayDoesNotOverwriteANewerToken() throws Exception {
        // given a keyed request, then a newer unkeyed one
        Account a = account();
        status(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-11"));
        status(mvc, AuthSupport.resetRequest(a.email()));
        String newer = nthToken(mail, a.email(), 2);
        String hash = db.resetTokenHash(a.email());

        // when
        status(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-11"));

        // then
        assertThat(db.resetTokenHash(a.email())).isEqualTo(hash);
        assertThat(status(mvc, AuthSupport.resetSubmit(newer, NEW_PASSWORD))).isEqualTo(204);
    }

    @Test
    @DisplayName(
            "PRR-12/13 (guard): repeated keyed requests for an unknown email make no token or email, and look the same")
    void unknownEmailStaysSilentAndIdentical() throws Exception {
        // given a known and an unknown address
        Account known = account();
        String unknown = AuthSupport.newEmail();

        // when each is requested twice with one key
        MockHttpServletResponse unknownFirst = response(mvc, keyed(AuthSupport.resetRequest(unknown), "prr-12"));
        MockHttpServletResponse unknownRetry = response(mvc, keyed(AuthSupport.resetRequest(unknown), "prr-12"));
        MockHttpServletResponse knownFirst = response(mvc, keyed(AuthSupport.resetRequest(known.email()), "prr-13"));
        MockHttpServletResponse knownRetry = response(mvc, keyed(AuthSupport.resetRequest(known.email()), "prr-13"));

        // then every answer is the same 202, and nothing exists for the unknown address
        assertThat(List.of(unknownFirst, unknownRetry, knownFirst, knownRetry))
                .allSatisfy(r -> assertThat(r.getStatus()).isEqualTo(202));
        assertThat(List.of(unknownRetry, knownFirst, knownRetry))
                .allSatisfy(r -> assertThat(r.getContentAsString()).isEqualTo(unknownFirst.getContentAsString()));
        assertThat(mail.sentTo(unknown)).isEmpty();
        assertThat(rows.count("select count(*) from password_reset_tokens")).isEqualTo(1);
    }

    @Test
    @DisplayName(
            "PRR-04/05 (policy, settled part): one key used for two addresses never changes the first User's token")
    void sameKeyForAnotherEmailLeavesTheFirstTokenAlone() throws Exception {
        // given
        Account a = account();
        Account b = account();
        status(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-4"));
        String hash = db.resetTokenHash(a.email());

        // when
        status(mvc, keyed(AuthSupport.resetRequest(b.email()), "prr-4"));

        // then
        assertThat(db.resetTokenHash(a.email())).isEqualTo(hash);
        settleResetMails(mail, a.email(), 1);
    }

    // ---------------------------------------------------------------- Reset submit (PRS)

    @Test
    @DisplayName("PRS-01/08: a Reset submit retried with its key is answered like the first, and the password stays")
    void sameKeyResetSubmitReplays() throws Exception {
        // given a submit whose response was lost
        Account a = account();
        String token = requestToken(a.email(), 1);
        assertThat(status(mvc, keyed(AuthSupport.resetSubmit(token, NEW_PASSWORD), "prs-1")))
                .isEqualTo(204);

        // when
        int retry = status(mvc, keyed(AuthSupport.resetSubmit(token, NEW_PASSWORD), "prs-1"));

        // then it is the first result (204), not "token invalid"
        assertThat(retry).isEqualTo(204);
        assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName("PRS-02/03: concurrent submits with one key run one reset, and none of them is reported as invalid")
    void concurrentSameKeyResetSubmitsAreOneOperation() throws Exception {
        // given
        Account a = account();
        String token = requestToken(a.email(), 1);

        // when
        List<Integer> statuses =
                RaceSupport.raceAll(6, () -> status(mvc, keyed(AuthSupport.resetSubmit(token, NEW_PASSWORD), "prs-3")));

        // then the one reset happened, and its duplicates were replays (or waited), never "token invalid" or a 5xx
        assertThat(statuses).contains(204);
        assertThat(statuses).allSatisfy(s -> assertThat(s).isIn(204, 409));
        assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName("PRS-09/10/11 (guard): a retried submit does not undo what happened after the reset")
    void replayAfterLaterChangesPerformsNoMutation() throws Exception {
        // given a reset, then a new sign-in, a password change that keeps it, and a failed sign-in
        Account a = account();
        String token = requestToken(a.email(), 1);
        status(mvc, keyed(AuthSupport.resetSubmit(token, NEW_PASSWORD), "prs-9"));
        Tokens later = AuthSupport.loginMobile(mvc, a.email(), NEW_PASSWORD);
        String newest = "the passphrase after the reset";
        assertThat(status(
                        mvc,
                        post("/api/v1/me/password")
                                .header("Authorization", later.bearer())
                                .contentType("application/json")
                                .content("""
                                        {"currentPassword":"%s","newPassword":"%s"}""".formatted(NEW_PASSWORD, newest))))
                .isEqualTo(204);
        assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(401);
        String sessionId = db.sessionIds(a.email()).stream()
                .filter(id -> db.sessionRevokedAt(id) == null)
                .findFirst()
                .orElseThrow();

        // when the original submit is retried
        status(mvc, keyed(AuthSupport.resetSubmit(token, NEW_PASSWORD), "prs-9"));

        // then the later Session, the later password and the failure count are all untouched
        assertThat(db.sessionRevokedAt(sessionId)).isNull();
        assertThat(db.failedLogins(a.email())).isEqualTo(1);
        assertThat(login(a.email(), newest)).isEqualTo(200);
    }

    @Test
    @DisplayName("PRS-12 (guard): a retried submit does not consume a newer token")
    void replayDoesNotConsumeANewerToken() throws Exception {
        // given a used token, then a new token
        Account a = account();
        String first = requestToken(a.email(), 1);
        status(mvc, keyed(AuthSupport.resetSubmit(first, NEW_PASSWORD), "prs-12"));
        String second = requestToken(a.email(), 2);

        // when
        status(mvc, keyed(AuthSupport.resetSubmit(first, NEW_PASSWORD), "prs-12"));

        // then
        assertThat(rows.resetRows(a.email())).isEqualTo(1);
        assertThat(status(mvc, AuthSupport.resetSubmit(second, "another new passphrase")))
                .isEqualTo(204);
    }

    @Test
    @DisplayName("PRS-04/05/15 (policy, settled part): one key with another token never changes the first password")
    void sameKeyWithAnotherTokenLeavesTheFirstPasswordAlone() throws Exception {
        // given
        Account a = account();
        Account b = account();
        String tokenA = requestToken(a.email(), 1);
        String tokenB = requestToken(b.email(), 1);
        assertThat(status(mvc, keyed(AuthSupport.resetSubmit(tokenA, NEW_PASSWORD), "prs-4")))
                .isEqualTo(204);

        // when a different payload reuses the key
        int reused = status(mvc, keyed(AuthSupport.resetSubmit(tokenB, "some other passphrase"), "prs-4"));

        // then the first User's password is as the first submit left it, and the answer is never A's success body
        assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(200);
        assertThat(login(a.email(), "some other passphrase")).isEqualTo(401);
        assertThat(reused).isNotEqualTo(500);
    }

    // ---------------------------------------------------------------- decided scope: the key and the operation

    private static void assertPayloadMismatch(MockHttpServletResponse reused) throws Exception {
        assertThat(reused.getStatus()).isEqualTo(422);
        assertThat((String) JsonPath.read(reused.getContentAsString(), "$.code"))
                .isEqualTo("IDEMPOTENCY_KEY_PAYLOAD_MISMATCH");
    }

    @Test
    @DisplayName(
            "PRR-04: an anonymous Reset request is scoped by key and operation: the key reused for another email is 422 and makes no token")
    void sameKeyForAnotherEmailIsAMismatch() throws Exception {
        // given a key used for the first User's email
        Account a = account();
        Account b = account();
        assertThat(status(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-4m")))
                .isEqualTo(202);
        String hash = db.resetTokenHash(a.email());

        // when the same key comes with the second User's email
        MockHttpServletResponse reused = response(mvc, keyed(AuthSupport.resetRequest(b.email()), "prr-4m"));

        // then it is refused as another payload, and neither User's token changed or appeared
        assertPayloadMismatch(reused);
        assertThat(db.resetTokenHash(a.email())).isEqualTo(hash);
        assertThat(rows.resetRows(b.email())).isZero();
        settleResetMails(mail, b.email(), 0);
    }

    @Test
    @DisplayName(
            "PRR-05: the same key with the same email in another spelling (case, spaces) is the same request: replayed, one token")
    void sameKeyWithTheSameEmailInAnotherSpellingIsTheSameRequest() throws Exception {
        // given
        Account a = account();
        MockHttpServletResponse first = response(mvc, keyed(AuthSupport.resetRequest(a.email()), "prr-5"));
        String hash = db.resetTokenHash(a.email());

        // when the retry spells the email differently (the request normalises it: strip, lower case)
        MockHttpServletResponse retry = response(
                mvc,
                keyed(AuthSupport.resetRequest("  " + a.email().toUpperCase(java.util.Locale.ROOT) + " "), "prr-5"));

        // then it is the first result, not a mismatch, and the committed token and its one email stand
        assertThat(first.getStatus()).isEqualTo(202);
        assertThat(retry.getStatus()).isEqualTo(202);
        assertThat(retry.getContentAsString()).isEqualTo(first.getContentAsString());
        assertThat(db.resetTokenHash(a.email())).isEqualTo(hash);
        settleResetMails(mail, a.email(), 1);
    }

    @Test
    @DisplayName(
            "PRS-04: an anonymous Reset submit is scoped by key and operation: the key reused with another token is 422 and consumes nothing")
    void sameKeyWithAnotherTokenIsAMismatch() throws Exception {
        // given
        Account a = account();
        Account b = account();
        String tokenA = requestToken(a.email(), 1);
        String tokenB = requestToken(b.email(), 1);
        assertThat(status(mvc, keyed(AuthSupport.resetSubmit(tokenA, NEW_PASSWORD), "prs-4m")))
                .isEqualTo(204);

        // when
        MockHttpServletResponse reused =
                response(mvc, keyed(AuthSupport.resetSubmit(tokenB, "some other passphrase"), "prs-4m"));

        // then the second User's token is still there and their password is the old one
        assertPayloadMismatch(reused);
        assertThat(rows.resetRows(b.email())).isEqualTo(1);
        assertThat(login(b.email(), AuthSupport.PASSWORD)).isEqualTo(200);
        assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName("PRS-05: the key reused with the same token and another password is 422 and keeps the first password")
    void sameKeyWithAnotherPasswordIsAMismatch() throws Exception {
        // given
        Account a = account();
        String token = requestToken(a.email(), 1);
        assertThat(status(mvc, keyed(AuthSupport.resetSubmit(token, NEW_PASSWORD), "prs-5m")))
                .isEqualTo(204);

        // when
        MockHttpServletResponse reused =
                response(mvc, keyed(AuthSupport.resetSubmit(token, "some other passphrase"), "prs-5m"));

        // then
        assertPayloadMismatch(reused);
        assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(200);
        assertThat(login(a.email(), "some other passphrase")).isEqualTo(401);
    }

    @Test
    @DisplayName(
            "PRS-15: one key on the Reset request and on the Reset submit is two operations: the submit really runs")
    void sameKeyOnAnotherOperationIsIndependent() throws Exception {
        // given a key used by a Reset request
        Account a = account();
        assertThat(status(mvc, keyed(AuthSupport.resetRequest(a.email()), "op-1")))
                .isEqualTo(202);
        String token = nthToken(mail, a.email(), 1);

        // when the same key is used by the Reset submit
        MockHttpServletResponse submit = response(mvc, keyed(AuthSupport.resetSubmit(token, NEW_PASSWORD), "op-1"));

        // then it ran for real: not the request's 202, not a mismatch, and the password changed
        assertThat(submit.getStatus()).isEqualTo(204);
        assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName("EVS-02 (scope): one key on the resend and on the verify is two operations: the verify really runs")
    void sameKeyOnResendAndVerifyAreIndependent() throws Exception {
        // given a key used by a resend
        Account a = account();
        assertThat(status(mvc, keyed(requestCode(a.tokens()), "op-2"))).isEqualTo(202);
        String code = nthCode(mail, a.email(), 2);

        // when the same key is used by the verify
        MockHttpServletResponse verify = response(mvc, keyed(verify(a.tokens(), code), "op-2"));

        // then
        assertThat(verify.getStatus()).isEqualTo(204);
        assertThat(rows.verifiedAt(a.email())).isNotNull();
    }

    // ---------------------------------------------------------------- scenarios that were folded, now their own tests

    @Test
    @DisplayName(
            "EVS-10: retrying the verify that burned the code gives the same answer and repeats no failure mutation")
    void retryingTheAttemptThatBurnedTheCodeRepeatsNothing() throws Exception {
        // given four wrong attempts, then a keyed fifth that burns the code
        Account a = account();
        String wrong = wrongCodeFor(a.firstCode());
        for (int i = 0; i < 4; i++) {
            assertThat(status(mvc, verify(a.tokens(), wrong))).isEqualTo(422);
        }
        MockHttpServletResponse burning = response(mvc, keyed(verify(a.tokens(), wrong), "evs-10"));
        String state = codeState(a.email());

        // when the client, not having seen the answer, retries it
        MockHttpServletResponse retry = response(mvc, keyed(verify(a.tokens(), wrong), "evs-10"));

        // then it is the same answer, the code is in the same state, and the email is still unverified
        assertThat(retry.getStatus()).isEqualTo(burning.getStatus());
        assertThat(retry.getContentAsString()).isEqualTo(burning.getContentAsString());
        assertThat(codeState(a.email())).isEqualTo(state);
        assertThat(rows.verifiedAt(a.email())).isNull();
    }

    /** Rows and attempts of the User's code, as one comparable string. */
    private String codeState(String email) {
        return rows.codeRows(email)
                + "/"
                + rows.count(
                        "select coalesce(max(attempts), -1) from email_verification_codes where user_id = (select id from users where email = ?)",
                        email);
    }

    @Test
    @DisplayName("XFC-29: a retried Reset submit does not revoke a Session opened after the first one")
    void replayedResetRevokesNoLaterSession() throws Exception {
        // given a keyed reset, then a new sign-in
        Account a = account();
        String token = requestToken(a.email(), 1);
        assertThat(status(mvc, keyed(AuthSupport.resetSubmit(token, NEW_PASSWORD), "xfc-29")))
                .isEqualTo(204);
        Tokens later = AuthSupport.loginMobile(mvc, a.email(), NEW_PASSWORD);
        assertThat(rows.activeSessions(a.email())).isEqualTo(1);

        // when the first submit is retried
        assertThat(status(mvc, keyed(AuthSupport.resetSubmit(token, NEW_PASSWORD), "xfc-29")))
                .isEqualTo(204);

        // then the later Session is still active and refreshes
        assertThat(rows.activeSessions(a.email())).isEqualTo(1);
        assertThat(status(mvc, AuthSupport.mobileRefresh(later.refreshToken()))).isEqualTo(200);
    }

    @Test
    @DisplayName(
            "XFC-37: a retried successful verify after a Password reset changes no verified time, password or Session")
    void verifyReplayAfterResetChangesNothing() throws Exception {
        // given a keyed successful verify, then a reset
        Account a = account();
        assertThat(status(mvc, keyed(verify(a.tokens(), a.firstCode()), "xfc-37")))
                .isEqualTo(204);
        var verifiedAt = rows.verifiedAt(a.email());
        assertThat(status(mvc, AuthSupport.resetSubmit(requestToken(a.email(), 1), NEW_PASSWORD)))
                .isEqualTo(204);

        // when the verify is retried (the status is the replay policy's; the absence of a mutation is not)
        MockHttpServletResponse retry = response(mvc, keyed(verify(a.tokens(), a.firstCode()), "xfc-37"));

        // then
        assertThat(retry.getStatus()).isLessThan(500);
        assertThat(rows.verifiedAt(a.email())).isEqualTo(verifiedAt);
        assertThat(rows.codeRows(a.email())).isZero();
        assertThat(rows.activeSessions(a.email())).isZero();
        assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(200);
    }
}
