package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.EmailChangeRequests;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The caller's User view at {@code GET /api/v1/me} (profile-and-avatar, ticket 01). */
@IntegrationTest
@AutoConfigureMockMvc
class MeIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final IdentityDb db;

    MeIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.db = new IdentityDb(jdbc);
    }

    private static MockHttpServletRequestBuilder me(Tokens caller) {
        return get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    @Test
    @DisplayName("A new User sees their email, an unverified email, no Pending email and the BUYER role")
    void newUserViewShowsEmailVerificationAndRoles() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);

        // when / then
        mvc.perform(me(caller))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.emailVerified").value(false))
                .andExpect(jsonPath("$.pendingEmail").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.roles").value(Matchers.contains("BUYER")))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    @DisplayName("After Email verification the view shows emailVerified true")
    void verifiedEmailShowsInTheView() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();

        // when
        mvc.perform(post("/api/v1/me/email-verification")
                        .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s"}""".formatted(code)))
                .andExpect(status().isNoContent());

        // then
        mvc.perform(me(caller)).andExpect(jsonPath("$.emailVerified").value(true));
    }

    @Test
    @DisplayName("The endpoint returns 401 without a token")
    void noTokenReturns401() throws Exception {
        mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName(
            "The view runs the same statements for a User with one Role as for one with two (N+1 guard), with a Pending email")
    void queryCountIsConstant() throws Exception {
        // given
        Tokens one = AuthSupport.registerMobile(mvc);
        String twoEmail = AuthSupport.newEmail();
        AuthSupport.register(mvc, twoEmail, true);
        db.grantRole(twoEmail, "SELLER");
        Tokens two = AuthSupport.loginMobile(mvc, twoEmail, AuthSupport.PASSWORD);
        mvc.perform(EmailChangeRequests.start(one, AuthSupport.newEmail(), AuthSupport.PASSWORD))
                .andExpect(status().isAccepted());
        mvc.perform(EmailChangeRequests.start(two, AuthSupport.newEmail(), AuthSupport.PASSWORD))
                .andExpect(status().isAccepted());

        // when
        int forOne = QueryCounter.count(() -> mvc.perform(me(one))
                .andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.pendingEmail").isNotEmpty()));
        int forTwo = QueryCounter.count(() -> mvc.perform(me(two))
                .andExpect(jsonPath("$.roles.length()").value(2))
                .andExpect(jsonPath("$.pendingEmail").isNotEmpty()));

        // then
        assertThat(forTwo).isEqualTo(forOne);
    }
}
