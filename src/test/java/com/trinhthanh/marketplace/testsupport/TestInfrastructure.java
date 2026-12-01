package com.trinhthanh.marketplace.testsupport;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

/**
 * The shared test infrastructure of every integration test: the singleton PostgreSQL and MinIO containers, and a fixed clock in
 * place of the application clock, so time-dependent logic is deterministic (testing.md#infrastructure). The clock is a
 * {@link TestClock}: it starts at {@link #NOW} and a test may advance it. {@link #FIXED} stays a fixed clock at
 * {@link #NOW}, for unit tests.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import({PostgresTestcontainer.class, MinioTestcontainer.class, GoogleKeysTestServer.class})
public class TestInfrastructure {

    public static final Instant NOW = Instant.parse("2026-11-29T10:15:30Z");
    public static final Clock FIXED = Clock.fixed(NOW, ZoneOffset.UTC);

    @Bean
    @Primary
    TestClock testClock() {
        return new TestClock();
    }

    /** Lets a test count the statements a request runs ({@link QueryCounter}). */
    @Bean
    static BeanPostProcessor queryCountingDataSource() {
        return QueryCounter.wrapDataSources();
    }

    /** Records outgoing mail instead of opening an SMTP connection. */
    @Bean
    @Primary
    RecordingMailSender recordingMailSender() {
        return new RecordingMailSender();
    }
}
