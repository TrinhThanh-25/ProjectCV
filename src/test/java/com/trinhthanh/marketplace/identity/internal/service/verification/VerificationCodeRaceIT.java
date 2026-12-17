package com.trinhthanh.marketplace.identity.internal.service.verification;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.requestCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.settleVerificationMails;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.status;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.verify;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.wrongCodeFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.trinhthanh.marketplace.identity.event.EmailVerificationRequestedEvent;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminBootstrapService;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.HeldRowLock;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VerifyResetDb;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.core.EventPublicationRepository;
import org.springframework.modulith.events.core.TargetEventPublication;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Audit tests (verification-reset audit): the Verification code row under concurrent resends and verifications on
 * real PostgreSQL. A request is parked inside its transaction by a spy on a repository that only waits
 * ({@link MethodGate}), the competing request is started and seen to block on the row lock, then the first is
 * released: both interleavings are deterministic. Covers EVR-13..18, EVS-16/18/19/20/22/23/26..32.
 * EVR-19/20 (replacing a burned or expired code) are covered by {@code VerificationCodeRulesIT}.
 */
@IntegrationTest
@AutoConfigureMockMvc
class VerificationCodeRaceIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final TestClock clock;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final VerifyResetDb rows;

    private final DataSource dataSource;

    /** Spies on collaborators that only wait: a repository proxy cannot run its real method, so these are the seams. */
    @MockitoSpyBean
    VerificationCodes verificationCodes;

    @MockitoSpyBean
    AdminBootstrapService adminBootstrap;

    @MockitoSpyBean
    EventPublicationRepository eventPublications;

    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final List<MethodGate> gates = new ArrayList<>();

    VerificationCodeRaceIT(
            MockMvc mvc, RecordingMailSender mail, TestClock clock, JdbcTemplate jdbc, DataSource dataSource) {
        this.dataSource = dataSource;
        this.mvc = mvc;
        this.mail = mail;
        this.clock = clock;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.rows = new VerifyResetDb(jdbc);
    }

    @AfterEach
    void stopWorkers() {
        gates.forEach(MethodGate::release);
        pool.shutdownNow();
    }

    private record Account(String email, Tokens tokens, String firstCode) {}

    private Account account() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        return new Account(email, tokens, nthCode(mail, email, 1));
    }

    private Future<Integer> async(Callable<Integer> call) {
        return pool.submit(call);
    }

    private static int await(Future<Integer> future) throws Exception {
        return future.get(30, TimeUnit.SECONDS);
    }

    /** After the User's Verification code was stored and before the transaction commits: the event is being published. */
    private static boolean isVerificationEvent(org.mockito.invocation.InvocationOnMock call) {
        return call.<TargetEventPublication>getArgument(0).getEvent() instanceof EmailVerificationRequestedEvent;
    }

    private MethodGate gate(MethodGate gate) {
        gates.add(gate);
        return gate;
    }

    @Test
    @DisplayName("EVR-14: resends that find no code row, while a code row appears under them, must both succeed")
    void resendsOnAMissingRowBothSucceed() throws Exception {
        // given a User with no code row, and a competing writer that has inserted one but not yet committed
        // (a third resend that got there first); both resends' UPDATE finds nothing and goes on to INSERT
        Account a = account();
        jdbc.update("delete from email_verification_codes where user_id = ?::uuid", db.userId(a.email()));
        HeldRowLock competing = HeldRowLock.hold(
                dataSource,
                "insert into email_verification_codes (id, user_id, code_hash, expires_at, attempts, created_at, updated_at)"
                        + " values (gen_random_uuid(), ?::uuid, 'concurrent', now() + interval '1 hour', 0, now(), now())",
                db.userId(a.email()));
        Future<Integer> first = async(() -> status(mvc, requestCode(a.tokens())));
        Future<Integer> second = async(() -> status(mvc, requestCode(a.tokens())));
        MethodGate.awaitBlockedOnLocks(jdbc, 2);

        // when the competing row commits
        competing.commit();

        // then neither resend fails on the one-row-per-User key, and one fresh code remains
        assertThat(await(first)).isEqualTo(202);
        assertThat(await(second)).isEqualTo(202);
        assertThat(rows.codeRows(a.email())).isEqualTo(1);
        assertThat(db.verificationAttempts(a.email())).isZero();
    }

    @Test
    @DisplayName(
            "EVR-13/15/16/18: many concurrent resends leave one row and one of the emailed codes is the current one")
    void concurrentResendsLeaveOneCurrentCode() throws Exception {
        // given
        Account a = account();

        // when five resends arrive together
        List<Integer> statuses = RaceSupport.raceAll(5, () -> status(mvc, requestCode(a.tokens())));

        // then all succeed, one row with no attempts remains, and exactly the emailed codes (not the first) can match
        // it
        assertThat(statuses).containsOnly(202);
        assertThat(rows.codeRows(a.email())).isEqualTo(1);
        assertThat(db.verificationAttempts(a.email())).isZero();
        settleVerificationMails(mail, a.email(), 6);
        int verifiedBy = 0;
        for (int n = 2; n <= 6 && verifiedBy == 0; n++) {
            if (status(mvc, verify(a.tokens(), nthCode(mail, a.email(), n))) == 204) {
                verifiedBy = n;
            }
        }
        assertThat(verifiedBy)
                .as("none of the emailed codes matches the stored one")
                .isPositive();
        assertThat(rows.verifiedAt(a.email())).isNotNull();
    }

    @Test
    @DisplayName("EVR-17: concurrent resends of different Users stay isolated")
    void resendsOfDifferentUsersAreIsolated() throws Exception {
        // given
        List<Account> accounts = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            accounts.add(account());
        }

        // when every User resends at the same moment
        List<Integer> statuses = RaceSupport.raceAll(accounts.stream()
                .<Callable<Integer>>map(a -> () -> status(mvc, requestCode(a.tokens())))
                .toList());

        // then each User's own new code verifies for them only
        assertThat(statuses).containsOnly(202);
        for (Account a : accounts) {
            assertThat(status(mvc, verify(a.tokens(), nthCode(mail, a.email(), 2))))
                    .isEqualTo(204);
        }
    }

    @Test
    @DisplayName(
            "EVS-16: a correct submission that waited on another correct one still gets the already-verified success")
    void secondCorrectSubmissionStillSucceeds() throws Exception {
        // given the first correct submission held after it verified the email, before it commits
        Account a = account();
        MethodGate firstCommit = gate(MethodGate.pauseBefore(call -> true));
        doAnswer(firstCommit.answer()).when(adminBootstrap).grantIfListed(any());
        Future<Integer> first = async(() -> status(mvc, verify(a.tokens(), a.firstCode())));
        firstCommit.awaitParked();

        // when a second correct submission starts and waits on the code row, then the first commits
        Future<Integer> second = async(() -> status(mvc, verify(a.tokens(), a.firstCode())));
        MethodGate.awaitBlockedOnLock(jdbc);
        firstCommit.release();

        // then both are 204: the second is a verification of an already verified email
        assertThat(await(first)).isEqualTo(204);
        assertThat(await(second)).isEqualTo(204);
        assertThat(rows.verifiedAt(a.email())).isNotNull();
    }

    @Test
    @DisplayName(
            "EVS-19/20: the final wrong attempt commits first: the burned code is not saved by a correct one after it")
    void finalWrongAttemptBurnsTheCodeBeforeTheCorrectOne() throws Exception {
        // given four wrong attempts, and the fifth held after it was counted
        Account a = account();
        for (int i = 0; i < 4; i++) {
            assertThat(status(mvc, verify(a.tokens(), wrongCodeFor(a.firstCode()))))
                    .isEqualTo(422);
        }
        MethodGate fifthCounted = gate(MethodGate.pauseBefore(call -> true));
        doAnswer(fifthCounted.answer()).when(verificationCodes).matches(any(), any());
        Future<Integer> fifth = async(() -> status(mvc, verify(a.tokens(), wrongCodeFor(a.firstCode()))));
        fifthCounted.awaitParked();

        // when the correct code arrives and waits, then the fifth commits
        Future<Integer> correct = async(() -> status(mvc, verify(a.tokens(), a.firstCode())));
        MethodGate.awaitBlockedOnLock(jdbc);
        fifthCounted.release();

        // then the code was burned: the correct one is refused and the email is not verified
        assertThat(await(fifth)).isEqualTo(422);
        assertThat(await(correct)).isEqualTo(422);
        assertThat(rows.verifiedAt(a.email())).isNull();
        assertThat(db.verificationAttempts(a.email())).isEqualTo(5);
    }

    @Test
    @DisplayName("EVS-18/19/20: the correct code commits first: the email is verified, the code gone, and no 5xx")
    void correctCodeCommitsBeforeTheFinalWrongAttempt() throws Exception {
        // given four wrong attempts, then a correct submission held after it verified the email
        Account a = account();
        for (int i = 0; i < 4; i++) {
            assertThat(status(mvc, verify(a.tokens(), wrongCodeFor(a.firstCode()))))
                    .isEqualTo(422);
        }
        MethodGate correctCommit = gate(MethodGate.pauseBefore(call -> true));
        doAnswer(correctCommit.answer()).when(adminBootstrap).grantIfListed(any());
        Future<Integer> correct = async(() -> status(mvc, verify(a.tokens(), a.firstCode())));
        correctCommit.awaitParked();

        // when a fifth wrong attempt waits on the code row, then the correct one commits
        Future<Integer> wrong = async(() -> status(mvc, verify(a.tokens(), wrongCodeFor(a.firstCode()))));
        MethodGate.awaitBlockedOnLock(jdbc);
        correctCommit.release();

        // then the email is verified and the code is gone, whatever the late wrong attempt was answered
        assertThat(await(correct)).isEqualTo(204);
        assertThat(await(wrong)).isIn(204, 422);
        assertThat(rows.verifiedAt(a.email())).isNotNull();
        assertThat(rows.codeRows(a.email())).isZero();
    }

    @Test
    @DisplayName("EVS-24/26: a resend that waited on a successful verification is refused and leaves no new code")
    void resendWaitingOnASuccessfulVerificationIsRefused() throws Exception {
        // given the verification held after it verified the email, before it commits
        Account a = account();
        MethodGate verifyCommit = gate(MethodGate.pauseBefore(call -> true));
        doAnswer(verifyCommit.answer()).when(adminBootstrap).grantIfListed(any());
        Future<Integer> verification = async(() -> status(mvc, verify(a.tokens(), a.firstCode())));
        verifyCommit.awaitParked();

        // when a resend (which saw an unverified email) waits on the code row, then the verification commits
        Future<Integer> resend = async(() -> status(mvc, requestCode(a.tokens())));
        MethodGate.awaitBlockedOnLock(jdbc);
        verifyCommit.release();

        // then the User is verified, so the resend is 409, no code is stored for them and no second email goes out
        assertThat(await(verification)).isEqualTo(204);
        assertThat(await(resend)).isEqualTo(409);
        assertThat(rows.codeRows(a.email()))
                .as("a verified User was given a new code")
                .isZero();
        settleVerificationMails(mail, a.email(), 1);
    }

    @Test
    @DisplayName("EVS-31: two resends that waited on a successful verification are all refused and leave no code")
    void manyResendsWaitingOnASuccessfulVerificationAreRefused() throws Exception {
        // given the verification held after it verified the email, before it commits
        Account a = account();
        MethodGate verifyCommit = gate(MethodGate.pauseBefore(call -> true));
        doAnswer(verifyCommit.answer()).when(adminBootstrap).grantIfListed(any());
        Future<Integer> verification = async(() -> status(mvc, verify(a.tokens(), a.firstCode())));
        verifyCommit.awaitParked();

        // when two resends (each saw an unverified email; the test pool has four connections) both wait on the code
        // row, then the verification commits
        List<Future<Integer>> resends = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            resends.add(async(() -> status(mvc, requestCode(a.tokens()))));
        }
        MethodGate.awaitBlockedOnLocks(jdbc, 2);
        verifyCommit.release();

        // then the User is verified, both resends are 409, no code exists and no second email went out
        assertThat(await(verification)).isEqualTo(204);
        for (Future<Integer> resend : resends) {
            assertThat(await(resend)).isEqualTo(409);
        }
        assertThat(rows.codeRows(a.email()))
                .as("a verified User was given a new code")
                .isZero();
        settleVerificationMails(mail, a.email(), 1);
    }

    @Test
    @DisplayName("EVS-30/32: a resend racing a correct verification must not leave a verified User with a live code")
    void resendRacingACorrectVerificationLeavesNoLiveCode() throws Exception {
        // given the verification held right after its attempt was counted (the code row is locked), at the hash
        // comparison
        Account a = account();
        MethodGate attemptCounted = gate(MethodGate.pauseBefore(call -> true));
        doAnswer(attemptCounted.answer()).when(verificationCodes).matches(any(), any());
        Future<Integer> verification = async(() -> status(mvc, verify(a.tokens(), a.firstCode())));
        attemptCounted.awaitParked();

        // when the resend waits to replace the code, then the verification runs to its commit
        Future<Integer> resend = async(() -> status(mvc, requestCode(a.tokens())));
        MethodGate.awaitBlockedOnLock(jdbc);
        attemptCounted.release();

        // then the email is verified and the late resend neither verified-by-stale-state nor made a live code
        assertThat(await(verification)).isEqualTo(204);
        assertThat(await(resend)).isEqualTo(409);
        assertThat(rows.verifiedAt(a.email())).isNotNull();
        assertThat(rows.codeRows(a.email()))
                .as("a verified User was given a new code")
                .isZero();
        settleVerificationMails(mail, a.email(), 1);
    }

    @Test
    @DisplayName("EVS-25/27: a verification waiting on a replacement cannot verify with the replaced code")
    void oldCodeWaitingOnAReplacementIsRefused() throws Exception {
        // given the resend held after it replaced the code, before it commits
        Account a = account();
        MethodGate replaced = gate(MethodGate.pauseBefore(VerificationCodeRaceIT::isVerificationEvent));
        doAnswer(replaced.answer()).when(eventPublications).create(any());
        Future<Integer> resend = async(() -> status(mvc, requestCode(a.tokens())));
        replaced.awaitParked();

        // when the old code is submitted and waits, then the replacement commits
        Future<Integer> oldCode = async(() -> status(mvc, verify(a.tokens(), a.firstCode())));
        MethodGate.awaitBlockedOnLock(jdbc);
        replaced.release();

        // then the old code is refused, the email stays unverified, and the new code verifies
        assertThat(await(resend)).isEqualTo(202);
        assertThat(await(oldCode)).isEqualTo(422);
        assertThat(rows.verifiedAt(a.email())).isNull();
        String newCode = nthCode(mail, a.email(), 2);
        if (!newCode.equals(a.firstCode())) {
            assertThat(status(mvc, verify(a.tokens(), newCode))).isEqualTo(204);
        }
    }

    @Test
    @DisplayName("EVS-28/29: a wrong attempt racing a replacement leaves the new code with no attempt against it")
    void attemptRacingAReplacementDoesNotCorruptTheNewCode() throws Exception {
        // given a wrong attempt held right after it was counted (the code row is locked)
        Account a = account();
        MethodGate attemptCounted = gate(MethodGate.pauseBefore(call -> true));
        doAnswer(attemptCounted.answer()).when(verificationCodes).matches(any(), any());
        Future<Integer> wrong = async(() -> status(mvc, verify(a.tokens(), wrongCodeFor(a.firstCode()))));
        attemptCounted.awaitParked();

        // when a resend waits to replace the code, then the attempt commits and the replacement follows
        Future<Integer> resend = async(() -> status(mvc, requestCode(a.tokens())));
        MethodGate.awaitBlockedOnLock(jdbc);
        attemptCounted.release();

        // then the new code starts at zero attempts and works
        assertThat(await(wrong)).isEqualTo(422);
        assertThat(await(resend)).isEqualTo(202);
        assertThat(db.verificationAttempts(a.email())).isZero();
        assertThat(status(mvc, verify(a.tokens(), nthCode(mail, a.email(), 2)))).isEqualTo(204);
    }

    @Test
    @DisplayName("EVS-22: concurrent verifications of different Users stay isolated")
    void verificationsOfDifferentUsersAreIsolated() throws Exception {
        // given
        List<Account> accounts = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            accounts.add(account());
        }

        // when every User verifies at the same moment, and the first User also guesses wrong
        List<Integer> statuses = RaceSupport.raceAll(accounts.stream()
                .<Callable<Integer>>map(a -> () -> status(mvc, verify(a.tokens(), a.firstCode())))
                .toList());

        // then all verified
        assertThat(statuses).containsOnly(204);
        for (Account a : accounts) {
            assertThat(rows.verifiedAt(a.email())).isNotNull();
        }
    }

    @Test
    @DisplayName("EVS-23: a code still works just inside its 5 minutes")
    void codeWorksJustBeforeItExpires() throws Exception {
        // given
        Account a = account();

        // when
        clock.advance(Duration.ofMinutes(4).plusSeconds(59));

        // then
        assertThat(status(mvc, verify(a.tokens(), a.firstCode()))).isEqualTo(204);
    }
}
