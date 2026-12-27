package com.trinhthanh.marketplace.identity.internal.service.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jwt.SignedJWT;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit P1/P2: the startup grant of ADMIN racing the writes that also grant it (ADM-05/09/13/14/15/17).
 * The listed emails are in {@code application-test.yml}, one per test. Either order is legal; the invariants are one
 * ADMIN row, the other roles kept, a verified User, and the Session intact.
 */
@IntegrationTest
@AutoConfigureMockMvc
class AdminBootstrapRaceIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final AdminBootstrapService bootstrap;
    private final IdentityDb db;

    AdminBootstrapRaceIT(MockMvc mvc, RecordingMailSender mail, AdminBootstrapService bootstrap, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.bootstrap = bootstrap;
        this.db = new IdentityDb(jdbc);
    }

    private static List<String> rolesInToken(String accessToken) throws Exception {
        return SignedJWT.parse(accessToken).getJWTClaimsSet().getStringListClaim("roles");
    }

    private Callable<Object> grant() {
        return () -> {
            bootstrap.grantAll();
            return "granted";
        };
    }

    @Test
    @DisplayName(
            "ADM-05/17: the startup check grants ADMIN to a verified listed User and leaves the earlier access token as it was")
    void startupGrantsAndLeavesTheOldToken() throws Exception {
        String email = "bootstrap-startup@example.com";
        Tokens t = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        bootstrap.grantAll();
        assertThat(db.roles(email)).containsExactlyInAnyOrder("BUYER", "ADMIN");
        assertThat(rolesInToken(t.accessToken())).doesNotContain("ADMIN");
    }

    @Test
    @DisplayName("ADM-09: granting ADMIN keeps the User's other roles")
    void otherRolesKept() throws Exception {
        String email = "bootstrap-roles-kept@example.com";
        AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        db.grantRole(email, "SELLER");
        bootstrap.grantAll();
        assertThat(db.roles(email)).containsExactlyInAnyOrder("BUYER", "SELLER", "ADMIN");
    }

    @Test
    @DisplayName("ADM-13: the startup check racing the Email verification leaves one ADMIN row and a verified User")
    void grantRacingVerification() throws Exception {
        String email = "bootstrap-race-verify@example.com";
        Tokens t = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();
        List<Object> r = RaceSupport.raceAll(
                List.of(grant(), () -> VerifyResetSupport.status(mvc, VerifyResetSupport.verify(t, code))));
        assertThat((Integer) r.get(1)).isLessThan(500);
        assertThat(db.emailVerified(email)).isTrue();
        assertThat(db.roles(email)).containsOnlyOnce("ADMIN");
    }

    @Test
    @DisplayName("ADM-14: the startup check racing a Password reset leaves one ADMIN row, and the new password works")
    void grantRacingPasswordReset() throws Exception {
        String email = "bootstrap-race-reset@example.com";
        AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        org.assertj.core.api.Assertions.assertThat(VerifyResetSupport.status(mvc, AuthSupport.resetRequest(email)))
                .isEqualTo(202);
        String link = VerifyResetSupport.nthToken(mail, email, 1);
        List<Object> r = RaceSupport.raceAll(List.of(
                grant(),
                () -> VerifyResetSupport.status(mvc, AuthSupport.resetSubmit(link, "a brand new passphrase"))));
        assertThat((Integer) r.get(1)).isEqualTo(204);
        assertThat(db.roles(email)).containsOnlyOnce("ADMIN");
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.loginRequest(email, "a brand new passphrase", true)))
                .isEqualTo(200);
    }

    @Test
    @DisplayName("ADM-15: the startup check racing a refresh keeps the Session, and a later refresh carries ADMIN")
    void grantRacingRefresh() throws Exception {
        String email = "bootstrap-race-refresh@example.com";
        Tokens t = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        List<Object> r = RaceSupport.raceAll(
                List.of(grant(), () -> VerifyResetSupport.response(mvc, AuthSupport.mobileRefresh(t.refreshToken()))));
        MockHttpServletResponse refresh = (MockHttpServletResponse) r.get(1);
        assertThat(refresh.getStatus()).isEqualTo(200);
        Tokens next = AuthSupport.tokensOf(refresh, true);
        MockHttpServletResponse later =
                VerifyResetSupport.response(mvc, AuthSupport.mobileRefresh(next.refreshToken()));
        assertThat(later.getStatus()).isEqualTo(200);
        assertThat(rolesInToken(AuthSupport.tokensOf(later, true).accessToken()))
                .contains("ADMIN");
        assertThat(db.roles(email)).containsOnlyOnce("ADMIN");
    }
}
