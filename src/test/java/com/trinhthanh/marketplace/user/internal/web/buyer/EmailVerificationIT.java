package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CapturedMail;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.user.UserApi;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Register sends a Verification code, and the User verifies it (email-verification-and-reset, ticket 02). The code is
 * read from the captured email, the way a User reads it from their inbox.
 */
@IntegrationTest
@AutoConfigureMockMvc
class EmailVerificationIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final UserApi users;
    private final IdentityDb db;
    private final TestClock clock;

    EmailVerificationIT(MockMvc mvc, RecordingMailSender mail, UserApi users, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.mail = mail;
        this.users = users;
        this.db = new IdentityDb(jdbc);
        this.clock = clock;
    }

    private static MockHttpServletRequestBuilder verify(Tokens caller, String code) {
        return post("/api/v1/me/email-verification")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code":"%s"}""".formatted(code));
    }

    private static String wrongCodeFor(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    private boolean isVerified(String email) {
        return users.isEmailVerified(new UserId(UUID.fromString(db.userId(email))));
    }

    @Test
    @DisplayName("Registering emails a 6-digit code, and typing it in verifies the email")
    void registerThenVerify() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();
        assertThat(isVerified(email)).isFalse();

        // when
        mvc.perform(verify(caller, code)).andExpect(status().isNoContent());

        // then
        assertThat(isVerified(email)).isTrue();
        assertThat(db.emailVerified(email)).isTrue();
        assertThat(db.verificationCodeHash(email)).isNull();
    }

    @Test
    @DisplayName("The email has a plain-text and an HTML part in Vietnamese, both holding the code and its lifetime")
    void emailContent() throws Exception {
        // given
        String email = AuthSupport.newEmail();

        // when
        AuthSupport.register(mvc, email, true);
        CapturedMail sent = mail.awaitTo(email);

        // then
        assertThat(sent.subject()).contains("Mã xác minh");
        assertThat(sent.text()).contains("5 phút");
        assertThat(sent.html()).contains("5 phút");
        assertThat(sent.verificationCodeInHtml()).isEqualTo(sent.verificationCode());
        assertThat(sent.from()).isEqualTo("no-reply@marketplace.test");
    }

    @Test
    @DisplayName("A wrong code is 422 USER_VERIFICATION_CODE_INVALID and the email stays unverified")
    void wrongCode() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();

        // when / then
        mvc.perform(verify(caller, wrongCodeFor(code)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("USER_VERIFICATION_CODE_INVALID"));
        assertThat(isVerified(email)).isFalse();
        // and the right code still works afterwards
        mvc.perform(verify(caller, code)).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("The stored hash is not a plain SHA-256 of the code")
    void storedHashIsKeyed() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();

        // when
        String stored = db.verificationCodeHash(email);

        // then
        String plainSha256 = HexFormat.of()
                .formatHex(MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8)));
        assertThat(stored).isNotNull().isNotEqualTo(plainSha256).isNotEqualTo(code);
        assertThat(stored).hasSize(64);
    }

    @Test
    @DisplayName("Verifying again once verified simply succeeds")
    void verifyingTwice() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();
        mvc.perform(verify(caller, code)).andExpect(status().isNoContent());

        // when / then even a wrong code is fine, because there is nothing left to prove
        mvc.perform(verify(caller, code)).andExpect(status().isNoContent());
        mvc.perform(verify(caller, wrongCodeFor(code))).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("A code is expired after 5 minutes: 422 USER_VERIFICATION_CODE_EXPIRED")
    void expiredCode() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();

        // when
        clock.advance(Duration.ofMinutes(5).plusSeconds(1));

        // then
        mvc.perform(verify(caller, code))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("USER_VERIFICATION_CODE_EXPIRED"));
        assertThat(isVerified(email)).isFalse();
    }

    @Test
    @DisplayName(
            "The 5th wrong attempt burns the code: it answers EXPIRED, since no attempt remains, and so does the right one")
    void fiveWrongAttemptsBurnTheCode() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();

        // when
        for (int attempt = 0; attempt < 4; attempt++) {
            mvc.perform(verify(caller, wrongCodeFor(code)))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("USER_VERIFICATION_CODE_INVALID"));
        }
        mvc.perform(verify(caller, wrongCodeFor(code)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("USER_VERIFICATION_CODE_EXPIRED"));

        // then
        mvc.perform(verify(caller, code))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("USER_VERIFICATION_CODE_EXPIRED"));
        assertThat(isVerified(email)).isFalse();
    }

    @Test
    @DisplayName("Parallel wrong guesses count at most 5 between them, so the code cannot be brute-forced in a burst")
    void parallelGuessesAreCapped() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();
        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);

        // when
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return mvc.perform(verify(caller, wrongCodeFor(code)))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }
        start.countDown();
        for (Future<Integer> result : results) {
            assertThat(result.get()).isEqualTo(422);
        }
        pool.shutdown();

        // then
        assertThat(db.verificationAttempts(email)).isEqualTo(5);
        mvc.perform(verify(caller, code))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("USER_VERIFICATION_CODE_EXPIRED"));
    }

    @Test
    @DisplayName("Something that is not 6 digits is 400 VALIDATION_FAILED")
    void malformedCode() throws Exception {
        // given
        Tokens caller = AuthSupport.registerMobile(mvc);

        // when / then
        mvc.perform(verify(caller, "12ab56"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("Verifying needs a signed-in User")
    void needsSignIn() throws Exception {
        // given / when / then
        mvc.perform(post("/api/v1/me/email-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"code":"123456"}"""))
                .andExpect(status().isUnauthorized());
    }
}
