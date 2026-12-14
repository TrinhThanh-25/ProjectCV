package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.ProbeController;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** Seller registration (seller-shop, ticket 02). */
@IntegrationTest
@AutoConfigureMockMvc
@Import(ProbeController.class)
class SellerRegistrationIT {

    private final MockMvc mvc;
    private final IdentityDb db;

    SellerRegistrationIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
    }

    private Tokens verifiedBuyer(String email, boolean mobile) throws Exception {
        Tokens tokens = AuthSupport.register(mvc, email, mobile);
        db.markEmailVerified(email);
        return tokens;
    }

    @Test
    @DisplayName(
            "A verified User registers as a Seller, and the new access token carries SELLER and opens seller paths")
    void registersAndNewTokensCarrySeller() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens old = verifiedBuyer(email, true);

        // when
        Tokens fresh = AuthSupport.tokensOf(
                mvc.perform(SellerSupport.registrationRequest(old, true))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.tokenType").value("Bearer"))
                        .andExpect(jsonPath("$.expiresIn").isNumber())
                        .andReturn()
                        .getResponse(),
                true);

        // then
        assertThat(db.roles(email)).containsExactly("BUYER", "SELLER");
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, fresh.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[?(@ == 'SELLER')]").exists());
        mvc.perform(get("/api/v1/seller/ping").header(HttpHeaders.AUTHORIZATION, fresh.bearer()))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/seller/ping").header(HttpHeaders.AUTHORIZATION, old.bearer()))
                .andExpect(status().isForbidden());
        assertThat(IdentityDb.sessionIdOf(fresh.accessToken())).isEqualTo(IdentityDb.sessionIdOf(old.accessToken()));
    }

    @Test
    @DisplayName("A browser gets the new Refresh token as the cookie and null in the body")
    void browserGetsRefreshCookie() throws Exception {
        // given
        Tokens old = verifiedBuyer(AuthSupport.newEmail(), false);

        // when
        MockHttpServletResponse response = mvc.perform(SellerSupport.registrationRequest(old, false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.refreshToken").isEmpty())
                .andReturn()
                .getResponse();

        // then
        assertThat(AuthSupport.cookieValue(response)).isNotEqualTo(old.refreshToken());
        assertThat(AuthSupport.setCookie(response))
                .contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/v1/auth/refresh");
    }

    @Test
    @DisplayName("A mobile client gets both tokens in the body and no cookie")
    void mobileGetsTokensInBody() throws Exception {
        // given
        Tokens old = verifiedBuyer(AuthSupport.newEmail(), true);

        // when
        MockHttpServletResponse response = mvc.perform(SellerSupport.registrationRequest(old, true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").isString())
                .andReturn()
                .getResponse();

        // then
        assertThat(AuthSupport.setCookie(response)).isNull();
    }

    @Test
    @DisplayName("A User without a verified email is refused and stays a Buyer")
    void unverifiedUserIsRefused() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);

        // when / then
        mvc.perform(SellerSupport.registrationRequest(tokens, true))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("IDENTITY_EMAIL_NOT_VERIFIED"));
        assertThat(db.roles(email)).containsExactly("BUYER");
    }

    @Test
    @DisplayName("Registering twice succeeds both times and leaves one SELLER row")
    void registeringTwiceIsHarmless() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens first = AuthSupport.tokensOf(
                mvc.perform(SellerSupport.registrationRequest(verifiedBuyer(email, true), true))
                        .andReturn()
                        .getResponse(),
                true);

        // when
        Tokens second = AuthSupport.tokensOf(
                mvc.perform(SellerSupport.registrationRequest(first, true))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse(),
                true);

        // then
        assertThat(db.roles(email)).containsExactly("BUYER", "SELLER");
        mvc.perform(get("/api/v1/seller/ping").header(HttpHeaders.AUTHORIZATION, second.bearer()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("The Refresh token from before fails, but the Session lives and the new token still refreshes")
    void oldRefreshTokenFailsWithoutEndingTheSession() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens old = verifiedBuyer(email, true);
        Tokens fresh = AuthSupport.tokensOf(
                mvc.perform(SellerSupport.registrationRequest(old, true))
                        .andReturn()
                        .getResponse(),
                true);

        // when / then the old token is gone, not used: no reuse detection
        mvc.perform(AuthSupport.mobileRefresh(old.refreshToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("IDENTITY_REFRESH_TOKEN_INVALID"));
        String session = db.sessionIds(email).get(0);
        assertThat(db.sessionRevokedAt(session)).isNull();
        assertThat(db.tokenCount(session)).isEqualTo(1);
        mvc.perform(AuthSupport.mobileRefresh(fresh.refreshToken())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Another Session of the User gets SELLER on its next refresh")
    void otherSessionGetsSellerOnRefresh() throws Exception {
        // given two Sessions
        String email = AuthSupport.newEmail();
        Tokens first = verifiedBuyer(email, true);
        Tokens second = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);

        // when the first registers
        mvc.perform(SellerSupport.registrationRequest(first, true)).andExpect(status().isOk());

        // then the second's refresh carries SELLER
        Tokens refreshed = AuthSupport.tokensOf(
                mvc.perform(AuthSupport.mobileRefresh(second.refreshToken()))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse(),
                true);
        mvc.perform(get("/api/v1/seller/ping").header(HttpHeaders.AUTHORIZATION, refreshed.bearer()))
                .andExpect(status().isOk());
    }
}
