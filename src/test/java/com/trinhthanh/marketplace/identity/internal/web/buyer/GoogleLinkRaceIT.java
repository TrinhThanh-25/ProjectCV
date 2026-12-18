package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.HeldRowLock;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit, GSI-48 (P0): a Google sign-in finds the User by email E, and before it locks that User's row
 * the User's email changes to F (a committed Email change). The Google ID token proved E, which the User no longer
 * owns, so the Google account must not be linked to that User. The sign-in is parked between its email lookup and its
 * row lock by a row lock the test holds; the held transaction carries the email change and commits it.
 */
@IntegrationTest
@AutoConfigureMockMvc
class GoogleLinkRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final DataSource dataSource;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private @Nullable HeldRowLock held;

    GoogleLinkRaceIT(MockMvc mvc, JdbcTemplate jdbc, DataSource dataSource) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.dataSource = dataSource;
    }

    @AfterEach
    void stopWorkers() throws Exception {
        if (held != null) {
            held.commit();
        }
        pool.shutdownNow();
    }

    @Test
    @DisplayName(
            "GSI-48: a Google sign-in for E that looked the User up by E, then E moved to F, links nothing to that User")
    void googleAccountIsNotLinkedToAUserWhoNoLongerOwnsTheEmail() throws Exception {
        // given a verified User owning E, and a Google sign-in for E parked after its email lookup
        String e = AuthSupport.newEmail();
        String f = AuthSupport.newEmail();
        AuthSupport.register(mvc, e, true);
        db.markEmailVerified(e);
        String userId = db.userId(e);
        held = HeldRowLock.hold(
                dataSource, "update users set email = ?, email_verified_at = now() where id = ?::uuid", f, userId);
        String idToken = TestGoogleIdToken.token().email(e).build();
        Future<Integer> signIn = pool.submit(() -> mvc.perform(AuthSupport.client(post("/api/v1/auth/google"), true)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"%s"}""".formatted(idToken)))
                .andReturn()
                .getResponse()
                .getStatus());
        MethodGate.awaitBlockedOnLock(jdbc);

        // when the email change (E to F) commits, then the sign-in resumes
        held.commit();
        held = null;
        signIn.get(30, TimeUnit.SECONDS);

        // then the User, who now owns F, has no Google account linked through the proof of E
        assertThat(jdbc.queryForObject("select email from users where id = ?::uuid", String.class, userId))
                .isEqualTo(f);
        assertThat(jdbc.queryForObject(
                        "select count(*) from google_accounts where user_id = ?::uuid", Integer.class, userId))
                .as("Google accounts linked to the User that moved to F")
                .isZero();
    }
}
