package com.trinhthanh.marketplace.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.identity.event.EmailChangeRequestedEvent;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.TestJwtKeysInitializer;
import java.time.Duration;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestConstructor;

/** The Email change code listener of {@code notification}, with only this module bootstrapped. */
@ApplicationModuleTest(extraIncludes = {"platform", "identity", "shared"})
@ActiveProfiles("test")
@ContextConfiguration(initializers = TestJwtKeysInitializer.class)
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@ImportAutoConfiguration(MailSenderAutoConfiguration.class)
@Import(TestInfrastructure.class)
class EmailChangeCodeMailModuleIT {

    private final RecordingMailSender mail;

    EmailChangeCodeMailModuleIT(RecordingMailSender mail) {
        this.mail = mail;
    }

    @Test
    @DisplayName("The same request delivered twice sends the same code to the Pending email both times")
    void codeListenerDeliveredTwice(Scenario scenario) {
        // given
        String pending = AuthSupport.newEmail();
        var event = new EmailChangeRequestedEvent(
                new UserId(UUID.randomUUID()), pending, "123456", TestInfrastructure.NOW.plus(Duration.ofMinutes(5)));

        // when
        scenario.publish(event)
                .andWaitForStateChange(() -> mail.sentTo(pending), sent -> sent.size() == 1)
                .andVerify(sent -> {});
        scenario.publish(event)
                .andWaitForStateChange(() -> mail.sentTo(pending), sent -> sent.size() == 2)
                .andVerify(sent -> {});

        // then
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> mail.sentTo(pending).size() == 2);
        assertThat(mail.sentTo(pending)).allSatisfy(sent -> {
            assertThat(sent.verificationCode()).isEqualTo("123456");
            assertThat(sent.subject()).contains("Mã xác minh");
        });
    }
}
