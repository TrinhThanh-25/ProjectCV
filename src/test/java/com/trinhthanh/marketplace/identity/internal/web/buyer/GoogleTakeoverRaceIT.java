package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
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
        for (int round = 0; round < ROUNDS; round++) {
            // given an unverified User, a burst of password logins and one Google sign-in, released together
            String email = AuthSupport.newEmail();
            AuthSupport.register(mvc, email, true);
            String idToken = TestGoogleIdToken.token().email(email).build();
            List<Callable<Object>> calls = new ArrayList<>();
            for (int i = 0; i < CALLERS; i++) {
                calls.add(() -> mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true))
                        .andReturn()
                        .getResponse());
            }
            calls.add(
                    () -> mvc.perform(google(idToken)).andReturn().getResponse().getStatus());

            // when
            List<Object> results = RaceSupport.raceAll(calls);

            // then every Session a password login opened is dead once the takeover has committed
            assertThat(results.get(CALLERS)).as("round %d", round).isEqualTo(200);
            for (Object result : results.subList(0, CALLERS)) {
                MockHttpServletResponse response = (MockHttpServletResponse) result;
                if (response.getStatus() == 200) {
                    String refreshToken = AuthSupport.tokensOf(response, true).refreshToken();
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
    }

    @Test
    @DisplayName("Password changes racing the takeover never give the first registrant a password back")
    void changesRacingTheTakeoverSetNoPassword() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given an unverified User, a burst of password changes and one Google sign-in, released together
            String email = AuthSupport.newEmail();
            Tokens registered = AuthSupport.register(mvc, email, true);
            String idToken = TestGoogleIdToken.token().email(email).build();
            List<String> newPasswords = new ArrayList<>();
            List<Callable<Integer>> calls = new ArrayList<>();
            for (int i = 0; i < CALLERS; i++) {
                String newPassword = "a new passphrase number " + i;
                newPasswords.add(newPassword);
                calls.add(() -> mvc.perform(changePassword(registered, newPassword))
                        .andReturn()
                        .getResponse()
                        .getStatus());
            }
            calls.add(
                    () -> mvc.perform(google(idToken)).andReturn().getResponse().getStatus());

            // when
            List<Integer> statuses = RaceSupport.raceAll(calls);

            // then no password signs in: a change either committed before the takeover, which removed it, or was
            // refused
            assertThat(statuses.get(CALLERS)).as("round %d", round).isEqualTo(200);
            assertThat(statuses.subList(0, CALLERS)).as("round %d", round).doesNotContain(500);
            for (String password : newPasswords) {
                assertThat(loginStatus(email, password))
                        .as("round %d: a password set by a change outlived the takeover", round)
                        .isEqualTo(401);
            }
            assertThat(loginStatus(email, AuthSupport.PASSWORD))
                    .as("round %d", round)
                    .isEqualTo(401);
        }
    }
}
