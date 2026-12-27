package com.trinhthanh.marketplace.identity.internal.service.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

/** Counting failed attempts for the Login lockout (issue 06), with the fixed clock at NOW. */
@IntegrationTest
class LoginAttemptServiceIT {

    private final LoginAttemptService attempts;
    private final IdentityDb db;

    LoginAttemptServiceIT(LoginAttemptService attempts, JdbcTemplate jdbc) {
        this.attempts = attempts;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("A failure recorded while the account is locked is not counted toward the next lock")
    void failureDuringTheLockIsNotCounted() {
        // given a locked account, as a parallel attempt that passed the lock check just before the lock sees it
        String email = AuthSupport.newEmail();
        UUID userId = UUID.fromString(db.insertUser(email));
        Instant until = TestInfrastructure.NOW.plus(Duration.ofMinutes(15));
        db.lockUntil(email, until);

        // when
        attempts.recordFailure(userId);

        // then
        assertThat(db.failedLogins(email)).isZero();
        assertThat(db.lockedUntil(email)).isEqualTo(until);
    }

    @Test
    @DisplayName("A failure after the lock has run out is counted again")
    void failureAfterTheLockIsCounted() {
        // given
        String email = AuthSupport.newEmail();
        UUID userId = UUID.fromString(db.insertUser(email));
        db.lockUntil(email, TestInfrastructure.NOW.minusSeconds(1));

        // when
        attempts.recordFailure(userId);

        // then
        assertThat(db.failedLogins(email)).isEqualTo(1);
    }
}
