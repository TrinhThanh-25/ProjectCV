package com.trinhthanh.marketplace.notification.internal.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.notification.internal.integration.exception.MailDeliveryException;
import jakarta.mail.internet.MimeMessage;
import java.io.PrintWriter;
import java.io.StringWriter;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** The SMTP adapter of {@code notification} (email-verification-and-reset, ticket 02). */
class SmtpMailSenderTest {

    private static final OutgoingMail MAIL =
            new OutgoingMail("someone@example.com", "Chủ đề", "Mã là 123456", "<p>Mã là 123456</p>");

    private static final class FailingSender extends JavaMailSenderImpl {
        @Override
        protected void doSend(MimeMessage[] mimeMessages, Object @Nullable [] originalMessages) {
            throw new MailSendException("connection refused for someone@example.com, body 123456");
        }
    }

    @Test
    @DisplayName("A send the mail server refuses throws, and the exception holds neither the address nor the code")
    void failedSendThrowsWithoutSecrets() {
        // given
        SmtpMailSender sender = new SmtpMailSender(new FailingSender(), "no-reply@marketplace.test");

        // when / then
        assertThatThrownBy(() -> sender.send(MAIL))
                .isInstanceOf(MailDeliveryException.class)
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain("someone@example.com", "123456"));
    }

    @Test
    @DisplayName(
            "The exception's causes hold neither the address nor the code either, since a failed listener logs the chain")
    void failedSendChainHasNoSecrets() {
        // given
        SmtpMailSender sender = new SmtpMailSender(new FailingSender(), "no-reply@marketplace.test");

        // when / then
        assertThatThrownBy(() -> sender.send(MAIL)).satisfies(e -> {
            StringWriter trace = new StringWriter();
            e.printStackTrace(new PrintWriter(trace));
            assertThat(trace.toString()).doesNotContain("someone@example.com", "123456");
        });
    }

    @Test
    @DisplayName("The mail's text form leaves out the address and the bodies")
    void toStringHidesTheRecipientAndTheBodies() {
        // given / when / then
        assertThat(MAIL.toString()).doesNotContain("someone@example.com", "123456");
    }
}
