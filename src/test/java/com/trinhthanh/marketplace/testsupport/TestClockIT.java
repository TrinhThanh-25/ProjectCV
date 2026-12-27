package com.trinhthanh.marketplace.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

/**
 * The movable test clock (email-verification-and-reset, ticket 01). The two tests run in a fixed order: the second one
 * proves that the clock moved by the first is back at NOW.
 */
@IntegrationTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class TestClockIT {

    private final Clock clock;
    private final TestClock testClock;

    TestClockIT(Clock clock, TestClock testClock) {
        this.clock = clock;
        this.testClock = testClock;
    }

    @Test
    @Order(1)
    @DisplayName("Advancing the test clock changes what the application reads as now")
    void advanceMovesApplicationTime() {
        // given
        assertThat(clock.instant()).isEqualTo(TestInfrastructure.NOW);

        // when
        testClock.advance(Duration.ofMinutes(6));

        // then
        Instant expected = TestInfrastructure.NOW.plus(Duration.ofMinutes(6));
        assertThat(clock.instant()).isEqualTo(expected);
    }

    @Test
    @Order(2)
    @DisplayName("A test that follows one that moved the clock sees NOW again")
    void clockIsResetBetweenTests() {
        // given / when / then
        assertThat(clock.instant()).isEqualTo(TestInfrastructure.NOW);
    }
}
