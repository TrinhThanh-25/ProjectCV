package com.trinhthanh.marketplace.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.identity.api.UserLockApi;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** The User-row lock that the {@code user} module takes before it writes Addresses (identity-module ticket 04). */
@IntegrationTest
class UserLockApiIT {

    private final UserLockApi locks;
    private final TransactionTemplate transaction;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    UserLockApiIT(UserLockApi locks, PlatformTransactionManager transactions, JdbcTemplate jdbc) {
        this.locks = locks;
        this.transaction = new TransactionTemplate(transactions);
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private UserId newUser() {
        return new UserId(UUID.fromString(db.insertUser(AuthSupport.newEmail())));
    }

    @Test
    @DisplayName("Locking a User inside a transaction succeeds")
    void locksInsideATransaction() {
        // given
        UserId user = newUser();

        // when / then
        transaction.executeWithoutResult(status -> locks.lockUser(user));
    }

    @Test
    @DisplayName("Locking without a transaction fails instead of opening one of its own")
    void failsWithoutATransaction() {
        // given
        UserId user = newUser();

        // when / then
        assertThatThrownBy(() -> locks.lockUser(user)).isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    @DisplayName("Locking a User that does not exist fails with IDENTITY_USER_NOT_FOUND")
    void missingUserFails() {
        // given
        UserId missing = new UserId(UUID.randomUUID());

        // when / then
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> locks.lockUser(missing)))
                .isInstanceOfSatisfying(
                        DomainException.class,
                        e -> assertThat(e.code()).isEqualTo(IdentityErrorCode.IDENTITY_USER_NOT_FOUND));
    }

    @Test
    @DisplayName("A second transaction waits for the first to end before it holds the lock")
    void secondTransactionWaits() throws Exception {
        // given
        UserId user = newUser();
        CountDownLatch firstHoldsLock = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CompletableFuture<Void> first = CompletableFuture.runAsync(() -> transaction.executeWithoutResult(status -> {
            locks.lockUser(user);
            firstHoldsLock.countDown();
            await(releaseFirst);
        }));
        assertThat(firstHoldsLock.await(10, TimeUnit.SECONDS)).isTrue();

        // when
        CompletableFuture<Void> second =
                CompletableFuture.runAsync(() -> transaction.executeWithoutResult(status -> locks.lockUser(user)));

        // then
        MethodGate.awaitBlockedOnLock(jdbc);
        assertThat(second).as("the second transaction is still waiting").isNotDone();
        releaseFirst.countDown();
        first.get(10, TimeUnit.SECONDS);
        second.get(10, TimeUnit.SECONDS);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("The first transaction was never released");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
