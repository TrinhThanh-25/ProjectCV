package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.response;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.PasswordCheckGate;
import com.trinhthanh.marketplace.testsupport.PasswordCheckGate.Pause;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/** The Idempotency-Key of an Email change start is taken in the writer, after the BCrypt check (concurrency.md). */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeIdempotencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    @Autowired
    PasswordEncoder encoder;

    private PasswordCheckGate gate;

    EmailChangeIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    @BeforeEach
    void installGate() {
        gate = new PasswordCheckGate(encoder);
    }

    @AfterEach
    void disarm() {
        gate.disarm();
    }

    @Test
    @DisplayName("a keyed start holds no transaction while the password is checked")
    void passwordCheckRunsOutsideTransaction() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        Pause parked = gate.arm(AuthSupport.PASSWORD);
        var pool = Executors.newSingleThreadExecutor();
        try {
            Future<MockHttpServletResponse> started = pool.submit(() ->
                    response(mvc, keyed(start(caller, AuthSupport.newEmail(), AuthSupport.PASSWORD), "idem-1")));
            parked.awaitParked();
            // then no connection sits inside a transaction, and the User row is free to lock
            Integer open = jdbc.queryForObject(
                    "select count(*) from pg_stat_activity where datname = current_database()"
                            + " and pid <> pg_backend_pid() and state like 'idle in transaction%'",
                    Integer.class);
            assertThat(open).as("transactions open during BCrypt").isZero();
            assertThat(jdbc.queryForList("select id from users where email = ? for update skip locked", email))
                    .as("User row lockable")
                    .hasSize(1);
            parked.release();
            assertThat(started.get().getStatus()).isEqualTo(202);
        } finally {
            parked.release();
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("a retry with the same key answers the first outcome and issues no second code")
    void retryReplays() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        var request = keyed(start(caller, AuthSupport.newEmail(), AuthSupport.PASSWORD), "idem-2");
        MockHttpServletResponse first = response(mvc, request);
        String hash = db.emailChangeCodeHash(email);
        MockHttpServletResponse second = response(mvc, request);
        assertThat(first.getStatus()).isEqualTo(202);
        assertThat(second.getStatus()).isEqualTo(202);
        assertThat(db.emailChangeCodeHash(email)).isEqualTo(hash);
    }

    @Test
    @DisplayName("parallel starts with the same key issue one code")
    void parallelSameKeyIssuesOnce() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String newEmail = AuthSupport.newEmail();
        List<MockHttpServletResponse> both = RaceSupport.raceAll(
                2, () -> response(mvc, keyed(start(caller, newEmail, AuthSupport.PASSWORD), "idem-3")));
        assertThat(both).extracting(MockHttpServletResponse::getStatus).containsOnly(202);
        assertThat(db.emailChangeRows(email)).isEqualTo(1);
    }
}
