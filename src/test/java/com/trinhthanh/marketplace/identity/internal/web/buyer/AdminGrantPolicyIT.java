package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit, decided policy: ADMIN is granted once a listed email is verified, by Google sign-in (ADM-19) and
 * by an Email change proof (ADM-20); a suspended User cannot register as a Seller (ADM-48). Written from the decision
 * (user, 2026-12-18), not from today's code: failures are findings.
 */
@IntegrationTest
@AutoConfigureMockMvc
class AdminGrantPolicyIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final IdentityDb db;

    AdminGrantPolicyIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("ADM-19 (decided): a first Google sign-in with a listed, verified email grants ADMIN next to BUYER")
    void googleSignInGrantsAdmin() throws Exception {
        String email = "bootstrap-google@example.com";
        String token =
                TestGoogleIdToken.token().subject("sub-adm19").email(email).build();
        int status = VerifyResetSupport.status(
                mvc,
                AuthSupport.client(post("/api/v1/auth/google"), true)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"%s"}""".formatted(token)));
        assertThat(status).isEqualTo(200);
        assertThat(db.roles(email)).containsExactlyInAnyOrder("BUYER", "ADMIN");
    }

    @Test
    @DisplayName("ADM-20 (decided): an Email change proof to a listed email grants ADMIN")
    void emailChangeProofGrantsAdmin() throws Exception {
        String listed = "bootstrap-email-change@example.com";
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        assertThat(VerifyResetSupport.status(mvc, start(t, listed, AuthSupport.PASSWORD)))
                .isEqualTo(202);
        String code = mail.awaitTo(listed).verificationCode();
        assertThat(VerifyResetSupport.status(mvc, prove(t, code))).isEqualTo(200);
        assertThat(db.roles(listed)).containsExactlyInAnyOrder("BUYER", "ADMIN");
    }

    @Test
    @DisplayName("ADM-48 (decided): a suspended User's Seller registration is refused and adds no SELLER role")
    void suspendedUserCannotRegisterAsSeller() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        db.suspend(email);
        int status = VerifyResetSupport.status(mvc, SellerSupport.registrationRequest(t, true));
        assertThat(status).isIn(401, 403);
        assertThat(db.roles(email)).containsExactly("BUYER");
    }
}
