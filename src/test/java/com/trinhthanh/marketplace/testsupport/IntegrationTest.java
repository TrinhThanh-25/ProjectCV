package com.trinhthanh.marketplace.testsupport;

import com.trinhthanh.marketplace.catalog.internal.repository.ProductRepository;
import com.trinhthanh.marketplace.identity.internal.repository.EmailChangeCodeRepository;
import com.trinhthanh.marketplace.identity.internal.repository.EmailVerificationCodeRepository;
import com.trinhthanh.marketplace.identity.internal.repository.RefreshTokenRepository;
import com.trinhthanh.marketplace.identity.internal.repository.SessionRepository;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminBootstrapService;
import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
import com.trinhthanh.marketplace.identity.internal.service.verification.EmailChangeWriter;
import com.trinhthanh.marketplace.identity.internal.service.verification.VerificationCodes;
import com.trinhthanh.marketplace.identity.profile.ProfileApi;
import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import com.trinhthanh.marketplace.media.internal.integration.ImageStorage;
import com.trinhthanh.marketplace.media.internal.repository.ImageRepository;
import com.trinhthanh.marketplace.notification.internal.integration.SmtpMailSender;
import com.trinhthanh.marketplace.notification.internal.repository.RecipientRepository;
import com.trinhthanh.marketplace.notification.internal.service.MailTemplates;
import com.trinhthanh.marketplace.payment.api.PaymentApi;
import com.trinhthanh.marketplace.platform.internal.repository.IdempotencyKeyRepository;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import com.trinhthanh.marketplace.user.internal.repository.AddressRepository;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.events.core.EventPublicationRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.TestExecutionListeners.MergeMode;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * Full application context on the shared PostgreSQL container, under the {@code test} profile, with every table truncated
 * before each test ({@link DatabaseCleanupListener}), a movable {@link TestClock} (reset to NOW after every test) and the
 * generated JWT public keys of {@link TestJwt}. Every fault seam (a spy for a test that fails or holds one step) is declared
 * here, once; a test reads a spy by autowiring the bean. Spies reset after each test. Constructor parameters of the test
 * class are autowired.
 *
 * <p>Tests share one cached Spring context, except where the configuration differs, which builds another one:
 *
 * <ul>
 *   <li>a class with its own {@code @TestPropertySource} (a rate limit or cap lowered so the test can reach it, or the
 *       {@code prod} profile in {@code ApiDocsDisabledInProdIT}): one context per distinct set of properties;
 *   <li>a class with its own {@code @Import} (a probe controller, a collector bean, a replaced Google keys server): one
 *       context per distinct import;
 *   <li>{@code ChunkedBodyLimitIT} and {@code ManagementEndpointsIT}, which need a real server port
 *       ({@code RANDOM_PORT});
 *   <li>the module tests in {@code notification} ({@code EmailChangeCodeMailModuleIT}, {@code RecipientDirectoryModuleIT},
 *       {@code RecipientEventOrderingIT}), which start only their own module and so do not use this annotation.
 * </ul>
 *
 * <p>The contexts are deliberately not merged: each variant changes a bean or property the others must not see.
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
@MockitoSpyBean(
        types = {
            ProductRepository.class,
            EmailChangeCodeRepository.class,
            EmailVerificationCodeRepository.class,
            RefreshTokenRepository.class,
            SessionRepository.class,
            UserRepository.class,
            AdminBootstrapService.class,
            SessionService.class,
            EmailChangeWriter.class,
            VerificationCodes.class,
            ProfileApi.class,
            InventoryApi.class,
            ImageStorage.class,
            ImageRepository.class,
            SmtpMailSender.class,
            RecipientRepository.class,
            MailTemplates.class,
            IdempotencyKeyRepository.class,
            ShopApi.class,
            PaymentApi.class,
            AddressRepository.class,
            EventPublicationRepository.class,
            PasswordEncoder.class
        })
public @interface IntegrationTest {}
