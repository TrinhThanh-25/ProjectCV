package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.NEW_PASSWORD;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthToken;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.settleResetMails;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.status;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.trinhthanh.marketplace.identity.event.EmailVerificationRequestedEvent;
import com.trinhthanh.marketplace.identity.event.PasswordResetRequestedEvent;
import com.trinhthanh.marketplace.identity.internal.service.verification.EmailChangeWriter;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.VerifyResetDb;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.invocation.InvocationOnMock;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.core.EventPublicationRepository;
import org.springframework.modulith.events.core.TargetEventPublication;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Audit tests (verification-reset audit): Reset requests and submits racing each other on real PostgreSQL, with the
 * same deterministic parking as {@link VerificationCodeRaceIT}. Covers PRR-15..19, PRS-19, PRS-22..27 (PRS-16/17/18
 * and PRS-06/07 are {@code PasswordResetTokenRaceIT}) and XFC-39/40.
 */
@IntegrationTest
@AutoConfigureMockMvc
class PasswordResetRaceIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final VerifyResetDb rows;

    /** Spies on collaborators that only wait or fail (a repository proxy cannot run its real method). */
    @MockitoSpyBean
    EmailChangeWriter emailChangeCodes;

    @MockitoSpyBean
    EventPublicationRepository eventPublications;

    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final List<MethodGate> gates = new ArrayList<>();

    PasswordResetRaceIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.rows = new VerifyResetDb(jdbc);
    }

    @AfterEach
    void stopWorkers() {
        gates.forEach(MethodGate::release);
        pool.shutdownNow();
    }

    private static boolean publishes(InvocationOnMock call, Class<?> event) {
        return event.isInstance(call.<TargetEventPublication>getArgument(0).getEvent());
    }

    private MethodGate gate(MethodGate gate) {
        gates.add(gate);
        return gate;
    }

    private Future<Integer> async(Callable<Integer> call) {
        return pool.submit(call);
    }

    private static int await(Future<Integer> future) throws Exception {
        return future.get(30, TimeUnit.SECONDS);
    }

    private String newUser() throws Exception {
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        return email;
    }

    private static String sha256(String token) throws Exception {
        return HexFormat.of()
                .formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    }

    private int login(String email, String password) throws Exception {
        return status(mvc, AuthSupport.loginRequest(email, password, true));
    }

    /** How many of the emailed tokens hash to the one stored token. */
    private long mailedTokensMatchingTheStoredOne(String email, int mails) throws Exception {
        String stored = db.resetTokenHash(email);
        long matching = 0;
        for (int n = 1; n <= mails; n++) {
            if (sha256(nthToken(mail, email, n)).equals(stored)) {
                matching++;
            }
        }
        return matching;
    }

    @Test
    @DisplayName(
            "PRR-15/17/19: concurrent Reset requests with no token yet leave one token, with the expiry of its own request")
    void concurrentRequestsWithoutARowLeaveOneToken() throws Exception {
        // given a User with no Reset link
        String email = newUser();
        assertThat(rows.resetRows(email)).isZero();

        // when six requests arrive together
        List<Integer> statuses = RaceSupport.raceAll(6, () -> status(mvc, AuthSupport.resetRequest(email)));

        // then all are 202, one token remains and it is one of the emailed ones, expiring 30 minutes from the request
        assertThat(statuses).containsOnly(202);
        settleResetMails(mail, email, 6);
        assertThat(rows.resetRows(email)).isEqualTo(1);
        assertThat(mailedTokensMatchingTheStoredOne(email, 6)).isEqualTo(1);
        assertThat(rows.resetExpiry(email)).isEqualTo(TestInfrastructure.NOW.plus(Duration.ofMinutes(30)));
    }

    @Test
    @DisplayName(
            "PRR-16/17: concurrent Reset requests replacing an existing token leave one token, one of the new ones")
    void concurrentRequestsReplacingAnExistingToken() throws Exception {
        // given a User who already has a Reset link
        String email = newUser();
        assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
        nthToken(mail, email, 1);

        // when five more requests arrive together
        List<Integer> statuses = RaceSupport.raceAll(5, () -> status(mvc, AuthSupport.resetRequest(email)));

        // then one token remains, and it is not the first one
        assertThat(statuses).containsOnly(202);
        settleResetMails(mail, email, 6);
        assertThat(rows.resetRows(email)).isEqualTo(1);
        assertThat(mailedTokensMatchingTheStoredOne(email, 6)).isEqualTo(1);
        assertThat(sha256(nthToken(mail, email, 1))).isNotEqualTo(db.resetTokenHash(email));
    }

    @Test
    @DisplayName("PRR-18: concurrent Reset requests of different Users stay isolated")
    void requestsOfDifferentUsersAreIsolated() throws Exception {
        // given
        List<String> emails = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            emails.add(newUser());
        }

        // when
        List<Integer> statuses = RaceSupport.raceAll(emails.stream()
                .<Callable<Integer>>map(e -> () -> status(mvc, AuthSupport.resetRequest(e)))
                .toList());

        // then each User's stored token is the one emailed to them
        assertThat(statuses).containsOnly(202);
        for (String email : emails) {
            settleResetMails(mail, email, 1);
            assertThat(mailedTokensMatchingTheStoredOne(email, 1)).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("PRS-19: concurrent resets of different Users change only their own passwords")
    void resetsOfDifferentUsersAreIsolated() throws Exception {
        // given five Users, each with a Reset link
        List<String> emails = new ArrayList<>();
        List<String> issued = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            String email = newUser();
            assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
            emails.add(email);
            issued.add(nthToken(mail, email, 1));
        }

        // when every reset is submitted at the same moment, each with its own password
        List<Integer> statuses = RaceSupport.raceAll(java.util.stream.IntStream.range(0, 5)
                .<Callable<Integer>>mapToObj(
                        i -> () -> status(mvc, AuthSupport.resetSubmit(issued.get(i), NEW_PASSWORD + " " + i)))
                .toList());

        // then
        assertThat(statuses).containsOnly(204);
        for (int i = 0; i < 5; i++) {
            assertThat(login(emails.get(i), NEW_PASSWORD + " " + i)).isEqualTo(200);
            assertThat(login(emails.get(i), AuthSupport.PASSWORD)).isEqualTo(401);
        }
    }

    @Test
    @DisplayName(
            "PRS-23/24: a Reset submit and a new Reset request for the same User, contending for the token row, both succeed")
    void consumptionAndReplacementDoNotDeadlock() throws Exception {
        // given a token whose submit is held right after it deleted the token row (not committed)
        String email = newUser();
        assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
        String first = nthToken(mail, email, 1);
        MethodGate consumed = gate(MethodGate.pauseBefore(call -> true));
        doAnswer(consumed.answer()).when(emailChangeCodes).discard(any());
        Future<Integer> submit = async(() -> status(mvc, AuthSupport.resetSubmit(first, NEW_PASSWORD)));
        consumed.awaitParked();

        // when a new request (which locks the User, then writes the token row) waits on it, then the submit goes on
        Future<Integer> request = async(() -> status(mvc, AuthSupport.resetRequest(email)));
        MethodGate.awaitBlockedOnLock(jdbc);
        consumed.release();

        // then neither is killed by a lock-order deadlock
        assertThat(await(submit)).as("the submit").isEqualTo(204);
        assertThat(await(request)).as("the request").isEqualTo(202);
        assertThat(login(email, NEW_PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName(
            "PRS-27: two Reset requests racing a submit of the old token: the submit wins once, one newest token remains")
    void manyReplacementsRacingAnOldTokenSubmit() throws Exception {
        // given a submit held right after it consumed the old token
        String email = newUser();
        assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
        String first = nthToken(mail, email, 1);
        MethodGate consumed = gate(MethodGate.pauseBefore(call -> true));
        doAnswer(consumed.answer()).when(emailChangeCodes).discard(any());
        Future<Integer> submit = async(() -> status(mvc, AuthSupport.resetSubmit(first, NEW_PASSWORD)));
        consumed.awaitParked();

        // when two requests queue (the test pool has four connections) behind it, then the submit goes on
        List<Future<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            requests.add(async(() -> status(mvc, AuthSupport.resetRequest(email))));
        }
        MethodGate.awaitBlockedOnLocks(jdbc, 2);
        consumed.release();

        // then nothing is killed by a deadlock, the old token reset the password once, and the stored token is
        // one of the two new ones (exactly one of the emailed tokens still works)
        assertThat(await(submit)).as("the submit").isEqualTo(204);
        for (Future<Integer> request : requests) {
            assertThat(await(request)).as("a request").isEqualTo(202);
        }
        assertThat(login(email, NEW_PASSWORD)).isEqualTo(200);
        assertThat(rows.resetRows(email)).isEqualTo(1);
        assertThat(mailedTokensMatchingTheStoredOne(email, 3)).isEqualTo(1);
        assertThat(status(mvc, AuthSupport.resetSubmit(first, "another new passphrase")))
                .isEqualTo(422);
    }

    @Test
    @DisplayName(
            "PRS-26: a submit that rolls back after consuming the token does not damage the replacement that waited")
    void rolledBackConsumptionLeavesTheReplacementIntact() throws Exception {
        // given a submit held after it consumed the token, which will fail instead of going on
        String email = newUser();
        assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
        String first = nthToken(mail, email, 1);
        MethodGate consumed =
                gate(MethodGate.pauseBefore(call -> true).thenFail(new IllegalStateException("injected")));
        doAnswer(consumed.answer()).when(emailChangeCodes).discard(any());
        Future<Integer> submit = async(() -> status(mvc, AuthSupport.resetSubmit(first, NEW_PASSWORD)));
        consumed.awaitParked();

        // when a new request waits on the token row, then the submit fails and rolls back
        Future<Integer> request = async(() -> status(mvc, AuthSupport.resetRequest(email)));
        MethodGate.awaitBlockedOnLock(jdbc);
        consumed.release();

        // then the request wins cleanly: the old password still works, the old token is replaced, the new one works
        assertThat(await(submit)).isEqualTo(500);
        assertThat(await(request)).isEqualTo(202);
        String second = nthToken(mail, email, 2);
        assertThat(login(email, AuthSupport.PASSWORD)).isEqualTo(200);
        assertThat(status(mvc, AuthSupport.resetSubmit(first, NEW_PASSWORD))).isEqualTo(422);
        assertThat(status(mvc, AuthSupport.resetSubmit(second, NEW_PASSWORD))).isEqualTo(204);
    }

    @Test
    @DisplayName("PRS-25: a replacement that rolls back leaves the old token usable for the submit that waited")
    void rolledBackReplacementLeavesTheOldTokenUsable() throws Exception {
        // given a new request held after it wrote the replacement token (not committed), which will fail
        String email = newUser();
        assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
        String first = nthToken(mail, email, 1);
        MethodGate replaced = gate(MethodGate.pauseBefore(call -> publishes(call, PasswordResetRequestedEvent.class))
                .thenFail(new IllegalStateException("injected")));
        doAnswer(replaced.answer()).when(eventPublications).create(any());
        Future<Integer> request = async(() -> status(mvc, AuthSupport.resetRequest(email)));
        replaced.awaitParked();

        // when a submit of the old token waits on the row, then the request fails and rolls back
        Future<Integer> submit = async(() -> status(mvc, AuthSupport.resetSubmit(first, NEW_PASSWORD)));
        MethodGate.awaitBlockedOnLock(jdbc);
        replaced.release();

        // then the old token was never replaced, so the submit succeeds exactly once
        assertThat(await(request)).isEqualTo(500);
        assertThat(await(submit)).isEqualTo(204);
        assertThat(login(email, NEW_PASSWORD)).isEqualTo(200);
        assertThat(rows.resetRows(email)).isZero();
    }

    @Test
    @DisplayName(
            "XFC-39/40: a Reset request made while the registration is uncommitted stores nothing; one after it works")
    void resetRequestDuringRegistration() throws Exception {
        // given a registration held after its first Verification code was stored and published, before it commits
        String email = AuthSupport.newEmail();
        MethodGate registering =
                gate(MethodGate.pauseBefore(call -> publishes(call, EmailVerificationRequestedEvent.class)));
        doAnswer(registering.answer()).when(eventPublications).create(any());
        Future<Integer> registration =
                async(() -> status(mvc, AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true)));
        registering.awaitParked();

        // when a Reset request for that address arrives
        int during = status(mvc, AuthSupport.resetRequest(email));

        // then it is the generic answer and creates no orphan token and no email
        assertThat(during).isEqualTo(202);
        assertThat(rows.count("select count(*) from password_reset_tokens")).isZero();
        settleResetMails(mail, email, 0);

        // when the registration commits
        registering.release();
        assertThat(await(registration)).isEqualTo(201);
        nthCode(mail, email, 1);

        // then a new request executes normally
        assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
        assertThat(status(mvc, AuthSupport.resetSubmit(nthToken(mail, email, 1), NEW_PASSWORD)))
                .isEqualTo(204);
    }
}
