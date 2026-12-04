package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * The unverified takeover racing the first registrant's own password requests (google-sign-in, issue 02, story 17). The
 * first registrant must keep nothing: no Session opened by a password login, and no password set by a change.
 */
@IntegrationTest
@AutoConfigureMockMvc
class GoogleTakeoverRaceIT {

    private static final int ROUNDS = 10;
    private static final int CALLERS = 6;

    private final MockMvc mvc;

    GoogleTakeoverRaceIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    private static MockHttpServletRequestBuilder google(String idToken) {
        return AuthSupport.client(post("/api/v1/auth/google"), true)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"idToken":"%s"}""".formatted(idToken));
    }

    private static MockHttpServletRequestBuilder changePassword(Tokens tokens, String newPassword) {
        return post("/api/v1/me/password")
                .header(HttpHeaders.AUTHORIZATION, tokens.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword":"%s","newPassword":"%s"}""".formatted(AuthSupport.PASSWORD, newPassword));
    }

    private int refreshStatus(String refreshToken) throws Exception {
        return mvc.perform(AuthSupport.mobileRefresh(refreshToken))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private int loginStatus(String email, String password) throws Exception {
        return mvc.perform(AuthSupport.loginRequest(email, password, true))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @Test
    @DisplayName("Password logins racing the takeover leave no Session behind for the first registrant")
    void loginsRacingTheTakeoverKeepNoSession() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(CALLERS + 1);
        try {
            for (int round = 0; round < ROUNDS; round++) {
                // given an unverified User, a burst of password logins and one Google sign-in, released together
                String email = AuthSupport.newEmail();
                AuthSupport.register(mvc, email, true);
                String idToken = TestGoogleIdToken.token().email(email).build();
                CountDownLatch start = new CountDownLatch(1);
                List<Future<MockHttpServletResponse>> logins = new ArrayList<>();
                for (int i = 0; i < CALLERS; i++) {
                    Callable<MockHttpServletResponse> login = () -> {
                        start.await();
                        return mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true))
                                .andReturn()
                                .getResponse();
                    };
                    logins.add(pool.submit(login));
                }
                Callable<Integer> takeover = () -> {
                    start.await();
                    return mvc.perform(google(idToken))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                };
                Future<Integer> google = pool.submit(takeover);

                // when
                start.countDown();

                // then every Session a password login opened is dead once the takeover has committed
                assertThat(google.get()).as("round %d", round).isEqualTo(200);
                for (Future<MockHttpServletResponse> login : logins) {
                    MockHttpServletResponse response = login.get();
                    if (response.getStatus() == 200) {
                        String refreshToken =
                                AuthSupport.tokensOf(response, true).refreshToken();
                        assertThat(refreshStatus(refreshToken))
                                .as("round %d: a password Session outlived the takeover", round)
                                .isEqualTo(401);
                    } else {
                        assertThat(response.getStatus()).as("round %d", round).isEqualTo(401);
                    }
                }
                assertThat(loginStatus(email, AuthSupport.PASSWORD))
                        .as("round %d", round)
                        .isEqualTo(401);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Password changes racing the takeover never give the first registrant a password back")
    void changesRacingTheTakeoverSetNoPassword() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(CALLERS + 1);
        try {
            for (int round = 0; round < ROUNDS; round++) {
                // given an unverified User, a burst of password changes and one Google sign-in, released together
                String email = AuthSupport.newEmail();
                Tokens registered = AuthSupport.register(mvc, email, true);
                String idToken = TestGoogleIdToken.token().email(email).build();
                CountDownLatch start = new CountDownLatch(1);
                List<String> newPasswords = new ArrayList<>();
                List<Future<Integer>> changes = new ArrayList<>();
                for (int i = 0; i < CALLERS; i++) {
                    String newPassword = "a new passphrase number " + i;
                    newPasswords.add(newPassword);
                    Callable<Integer> change = () -> {
                        start.await();
                        return mvc.perform(changePassword(registered, newPassword))
                                .andReturn()
                                .getResponse()
                                .getStatus();
                    };
                    changes.add(pool.submit(change));
                }
                Callable<Integer> takeover = () -> {
                    start.await();
                    return mvc.perform(google(idToken))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                };
                Future<Integer> google = pool.submit(takeover);

                // when
                start.countDown();

                // then no password signs in: a change either committed before the takeover, which removed it, or was
                // refused
                assertThat(google.get()).as("round %d", round).isEqualTo(200);
                for (Future<Integer> change : changes) {
                    assertThat(change.get()).as("round %d", round).isNotEqualTo(500);
                }
                for (String password : newPasswords) {
                    assertThat(loginStatus(email, password))
                            .as("round %d: a password set by a change outlived the takeover", round)
                            .isEqualTo(401);
                }
                assertThat(loginStatus(email, AuthSupport.PASSWORD))
                        .as("round %d", round)
                        .isEqualTo(401);
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
