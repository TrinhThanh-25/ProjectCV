package com.trinhthanh.marketplace.testsupport;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.TestExecutionListeners.MergeMode;

/**
 * Full application context on the shared PostgreSQL container, under the {@code test} profile, with every table truncated
 * before each test ({@link DatabaseCleanupListener}), a movable {@link TestClock} (reset to NOW after every test) and the
 * generated JWT public keys of {@link TestJwt}. Constructor parameters of the test class are autowired.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest
@ActiveProfiles("test")
@ContextConfiguration(initializers = TestJwtKeysInitializer.class)
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@Import(TestInfrastructure.class)
@TestExecutionListeners(
        listeners = {DatabaseCleanupListener.class, TestClockResetListener.class},
        mergeMode = MergeMode.MERGE_WITH_DEFAULTS)
public @interface IntegrationTest {}
