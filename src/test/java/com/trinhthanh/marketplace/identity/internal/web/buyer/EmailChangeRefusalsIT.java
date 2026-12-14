package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.me;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.wrongCodeFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The refusals of an Email change, at start and at proof (profile-and-avatar, ticket 03). */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeRefusalsIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final TestClock clock;
    private final IdentityDb db;

    EmailChangeRefusalsIT(MockMvc mvc, RecordingMailSender mail, TestClock clock, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.clock = clock;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("Wrong passwords are 422 and count; the fifth locks, and the sixth start and a sign-in are 423")
    void wrongPasswordIsRefusedAndLocks() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);

        // when
        for (int i = 0; i < 5; i++) {
            mvc.perform(start(caller, next, "not the password"))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("IDENTITY_CURRENT_PASSWORD_INCORRECT"));
        }

        // then
        mvc.perform(start(caller, next, AuthSupport.PASSWORD))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.code").value("IDENTITY_LOGIN_LOCKED"))
                .andExpect(header().exists("Retry-After"));
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)).andExpect(status().isLocked());
        assertThat(mail.sentTo(next)).isEmpty();
    }

    @Test
    @DisplayName("A suspended User's start is 403 after the password check, and no code is sent")
    void suspendedUserIsRefused() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        db.suspend(email);

        // when / then
        mvc.perform(start(caller, next, "not the password"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_CURRENT_PASSWORD_INCORRECT"));
        mvc.perform(start(caller, next, AuthSupport.PASSWORD))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("IDENTITY_ACCOUNT_SUSPENDED"));
        assertThat(mail.sentTo(next)).isEmpty();
    }

    @Test
    @DisplayName("More than 5 wrong passwords sent together lock the account and the count is not undercounted")
    void parallelWrongPasswordsLockTheAccount() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);

        // when
        List<Integer> statuses = RaceSupport.raceAll(
                8,
                () -> mvc.perform(start(caller, next, "not the password"))
                        .andReturn()
                        .getResponse()
                        .getStatus());

        // then
        assertThat(statuses).allMatch(s -> s == 422 || s == 423);
        assertThat(db.lockedUntil(email)).isNotNull();
        // the attempts that counted before the lock reset the count to 0 on locking, so none is left over unlocked
        assertThat(statuses.stream().filter(s -> s == 422).count()).isGreaterThanOrEqualTo(5);
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)).andExpect(status().isLocked());
    }

    @Test
    @DisplayName(
            "The current address in other case is 422 IDENTITY_EMAIL_UNCHANGED; a taken one is 409; no code is sent")
    void takenAndUnchangedAddressesAreRefused() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String taken = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        AuthSupport.register(mvc, taken, true);

        // when / then
        mvc.perform(start(caller, email.toUpperCase(java.util.Locale.ROOT), AuthSupport.PASSWORD))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_EMAIL_UNCHANGED"));
        mvc.perform(start(caller, taken, AuthSupport.PASSWORD))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDENTITY_EMAIL_TAKEN"));
        mvc.perform(me(caller)).andExpect(jsonPath("$.pendingEmail").doesNotExist());
        assertThat(db.emailChangeAttempts(email)).isEqualTo(-1);
        assertThat(mail.sentTo(taken)).hasSize(1); // only its own registration code
    }

    @Test
    @DisplayName("A malformed address, an address over 254 characters and a missing password are 400")
    void malformedInputIsRefused() throws Exception {
        // given
        Tokens caller = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        String tooLong = "a".repeat(250) + "@x.io";

        // when / then
        for (String bad : List.of("not-an-email", tooLong)) {
            mvc.perform(start(caller, bad, AuthSupport.PASSWORD))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/me/email-change")
                        .header("Authorization", caller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"newEmail":"%s"}""".formatted(AuthSupport.newEmail())))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("A wrong code is 422 INVALID and counted; the right one then still switches")
    void wrongCodeThenRightCode() throws Exception {
        // given
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();

        // when
        mvc.perform(prove(caller, wrongCodeFor(code)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_VERIFICATION_CODE_INVALID"));

        // then
        mvc.perform(prove(caller, code))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(next));
    }

    @Test
    @DisplayName("Five wrong codes burn the row, and the right code is 422 EXPIRED afterwards")
    void fiveWrongCodesBurnTheRightOne() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();

        // when
        for (int i = 0; i < 4; i++) {
            mvc.perform(prove(caller, wrongCodeFor(code)))
                    .andExpect(jsonPath("$.code").value("IDENTITY_VERIFICATION_CODE_INVALID"));
        }
        mvc.perform(prove(caller, wrongCodeFor(code)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_VERIFICATION_CODE_EXPIRED"));

        // then
        mvc.perform(prove(caller, code))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_VERIFICATION_CODE_EXPIRED"));
        mvc.perform(me(caller)).andExpect(jsonPath("$.email").value(email));
    }

    @Test
    @DisplayName("With no Email change started the proof is 422 EXPIRED")
    void noRowIsExpired() throws Exception {
        Tokens caller = AuthSupport.register(mvc, AuthSupport.newEmail(), true);

        mvc.perform(prove(caller, "123456"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_VERIFICATION_CODE_EXPIRED"));
    }

    @Test
    @DisplayName("A code proven 5 minutes and 1 second later is 422 EXPIRED, and /me no longer shows the Pending email")
    void expiredCodeIsRefused() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();

        // when
        clock.advance(Duration.ofMinutes(5).plusSeconds(1));

        // then
        mvc.perform(prove(caller, code))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_VERIFICATION_CODE_EXPIRED"));
        mvc.perform(me(caller)).andExpect(jsonPath("$.pendingEmail").doesNotExist());
    }

    @Test
    @DisplayName("A Google-only User with no password is told 422 IDENTITY_PASSWORD_NOT_SET")
    void passwordlessUserIsToldToSetOne() throws Exception {
        // given
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();
        var response = mvc.perform(AuthSupport.client(
                                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                        "/api/v1/auth/google"),
                                true)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"%s"}""".formatted(token.build())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        Tokens caller = AuthSupport.tokensOf(response, true);

        // when / then
        mvc.perform(start(caller, AuthSupport.newEmail(), "anything at all"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_PASSWORD_NOT_SET"));
    }
}
