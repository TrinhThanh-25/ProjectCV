package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.nimbusds.jwt.SignedJWT;
import com.trinhthanh.marketplace.identity.event.EmailChangeRequestedEvent;
import com.trinhthanh.marketplace.identity.event.UserDisplayNameChangedEvent;
import com.trinhthanh.marketplace.identity.event.UserEmailChangedEvent;
import com.trinhthanh.marketplace.identity.event.UserRegisteredEvent;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The published identity events (NEV-01..05), Google token rules (GSI-07/11/12/17/50) and Seller registration claims (SLR-03/07/20). */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class IdentityEventsAndRulesIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final RecordingMailSender mail;

    @Autowired
    ApplicationEvents events;

    IdentityEventsAndRulesIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.mail = mail;
    }

    private static MockHttpServletRequestBuilder google(String idToken) {
        return AuthSupport.client(post("/api/v1/auth/google"), true)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"idToken":"%s"}""".formatted(idToken));
    }

    @Test
    @DisplayName(
            "NEV-01/02/03/04/05: the four identity events have the right type, user id, payload and Clock time, and no password")
    void identityEventsCarryTheRightData() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String userId = db.userId(email);
        assertThat(VerifyResetSupport.status(
                        mvc,
                        put("/api/v1/me/profile")
                                .header(HttpHeaders.AUTHORIZATION, t.bearer())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                {"displayName":"Event Name"}""")))
                .isEqualTo(200);
        assertThat(VerifyResetSupport.status(mvc, start(t, target, AuthSupport.PASSWORD)))
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        assertThat(VerifyResetSupport.status(mvc, prove(t, code))).isEqualTo(200);

        List<UserRegisteredEvent> registered = events.stream(UserRegisteredEvent.class)
                .filter(e -> e.email().equals(email))
                .toList();
        assertThat(registered).hasSize(1);
        assertThat(registered.get(0).userId().value().toString()).isEqualTo(userId);
        assertThat(registered.get(0).registeredAt()).isEqualTo(TestInfrastructure.NOW);
        assertThat(registered.get(0).toString()).doesNotContain(AuthSupport.PASSWORD);

        List<UserDisplayNameChangedEvent> renamed = events.stream(UserDisplayNameChangedEvent.class)
                .filter(e -> e.userId().value().toString().equals(userId))
                .toList();
        assertThat(renamed).hasSize(1);
        assertThat(renamed.get(0).displayName()).isEqualTo("Event Name");
        assertThat(renamed.get(0).changedAt()).isEqualTo(TestInfrastructure.NOW);

        List<EmailChangeRequestedEvent> requested = events.stream(EmailChangeRequestedEvent.class)
                .filter(e -> e.userId().value().toString().equals(userId))
                .toList();
        assertThat(requested).hasSize(1);
        assertThat(requested.get(0).toString())
                .contains(TestInfrastructure.NOW
                        .plus(java.time.Duration.ofMinutes(5))
                        .toString())
                .doesNotContain(AuthSupport.PASSWORD, code);

        List<UserEmailChangedEvent> changed = events.stream(UserEmailChangedEvent.class)
                .filter(e -> e.userId().value().toString().equals(userId))
                .toList();
        assertThat(changed).hasSize(1);
        UserEmailChangedEvent event = changed.get(0);
        assertThat(event.oldEmail()).isEqualTo(email);
        assertThat(event.newEmail()).isEqualTo(target);
        assertThat(event.toString()).contains(TestInfrastructure.NOW.toString()).doesNotContain(AuthSupport.PASSWORD);
    }

    @Test
    @DisplayName(
            "GSI-07/11/12/17: a token with no subject, a missing, blank or oversized idToken, or an unknown key is refused and creates nothing")
    void rejectedTokensCreateNothing() throws Exception {
        String email = AuthSupport.newEmail();
        assertThat(VerifyResetSupport.status(
                        mvc,
                        google(TestGoogleIdToken.token()
                                .subject("")
                                .email(email)
                                .build())))
                .isIn(400, 401);
        assertThat(VerifyResetSupport.status(
                        mvc,
                        google(TestGoogleIdToken.token()
                                .signedByOtherKey()
                                .email(email)
                                .build())))
                .isEqualTo(401);
        for (String bad : List.of("", "   ", "not.a.jwt", "x".repeat(20_000))) {
            assertThat(VerifyResetSupport.status(mvc, google(bad)))
                    .as("idToken of length %d", bad.length())
                    .isIn(400, 401);
        }
        assertThat(IdentityDb.count(jdbc, "select count(*) from users where email = ?", email))
                .isZero();
    }

    @Test
    @DisplayName("GSI-50: a second Google sign-in of a taken-over User is a plain sign-in: one User, one link")
    void repeatedTakeover() throws Exception {
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String sub = "sub-" + java.util.UUID.randomUUID();
        String token = TestGoogleIdToken.token().subject(sub).email(email).build();
        assertThat(VerifyResetSupport.status(mvc, google(token))).isEqualTo(200);
        assertThat(VerifyResetSupport.status(mvc, google(token))).isEqualTo(200);
        assertThat(IdentityDb.count(jdbc, "select count(*) from users where email = ?", email))
                .isEqualTo(1);
        assertThat(IdentityDb.count(jdbc, "select count(*) from google_accounts where google_sub = ?", sub))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("SLR-03/07: registration keeps BUYER and the earlier access token keeps its claims")
    void registrationKeepsRolesAndOldClaims() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        assertThat(VerifyResetSupport.status(mvc, SellerSupport.registrationRequest(buyer, true)))
                .isEqualTo(200);
        assertThat(db.roles(email)).containsExactlyInAnyOrder("BUYER", "SELLER");
        assertThat(SignedJWT.parse(buyer.accessToken()).getJWTClaimsSet().getStringListClaim("roles"))
                .containsExactly("BUYER");
    }

    @Test
    @DisplayName("SLR-20: a registration racing an Email change proof lands both the SELLER role and the new email")
    void registrationRacingAnEmailChange() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        assertThat(VerifyResetSupport.status(mvc, start(t, target, AuthSupport.PASSWORD)))
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        String userId = db.userId(email);
        List<Integer> r = RaceSupport.raceAll(List.<Callable<Integer>>of(
                () -> VerifyResetSupport.status(mvc, SellerSupport.registrationRequest(t, true)),
                () -> VerifyResetSupport.status(mvc, prove(t, code))));
        assertThat(r.get(0)).isEqualTo(200);
        assertThat(r.get(1)).isEqualTo(200);
        assertThat(jdbc.queryForObject("select email from users where id = ?::uuid", String.class, userId))
                .isEqualTo(target);
        assertThat(IdentityDb.count(
                        jdbc, "select count(*) from user_roles where user_id = ?::uuid and role = 'SELLER'", userId))
                .isEqualTo(1);
    }
}
