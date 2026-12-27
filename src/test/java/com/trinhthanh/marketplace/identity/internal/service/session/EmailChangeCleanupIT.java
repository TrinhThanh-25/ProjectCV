package com.trinhthanh.marketplace.identity.internal.service.session;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

/** The daily cleanup also deletes Pending email rows that expired more than a day ago. */
@IntegrationTest
class EmailChangeCleanupIT {

    private final SessionCleanupService cleanup;
    private final IdentityDb db;
    private final TestClock clock;

    EmailChangeCleanupIT(SessionCleanupService cleanup, JdbcTemplate jdbc, TestClock clock) {
        this.cleanup = cleanup;
        this.clock = clock;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("A Pending email expired over a day ago is deleted, and one expired an hour ago is kept")
    void removesExpiredKeepsFresh() {
        // given
        String old = AuthSupport.newEmail();
        String recent = AuthSupport.newEmail();
        db.insertUser(old);
        db.insertUser(recent);
        db.insertEmailChangeCode(old, AuthSupport.newEmail(), TestInfrastructure.NOW);
        db.insertEmailChangeCode(recent, AuthSupport.newEmail(), TestInfrastructure.NOW.plus(Duration.ofHours(24)));
        clock.advance(Duration.ofHours(25));

        // when
        cleanup.deleteExpiredCodesAndTokens();

        // then
        assertThat(db.emailChangeRows(old)).isZero();
        assertThat(db.emailChangeRows(recent)).isEqualTo(1);
    }
}
