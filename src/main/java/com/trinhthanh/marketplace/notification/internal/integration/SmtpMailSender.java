package com.trinhthanh.marketplace.notification.internal.integration;

import com.trinhthanh.marketplace.notification.internal.integration.exception.MailDeliveryException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

/** Sends over SMTP. Locally the server is Mailpit, which keeps every message for a developer to read. */
public class SmtpMailSender {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpMailSender(JavaMailSender mailSender, String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    /**
     * Sends the mail.
     *
     * @throws MailDeliveryException when it cannot be sent, so the caller's work stays undone and is retried
     */
    public void send(OutgoingMail mail) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(from);
            helper.setTo(mail.to());
            helper.setSubject(mail.subject());
            // Both parts: a client that cannot show HTML still shows the text.
            helper.setText(mail.text(), mail.html());
            mailSender.send(message);
        } catch (MessagingException | MailException e) {
            // Only the failure's type goes on. The cause is dropped, because an SMTP error often names the rejected
            // address, and a failed listener logs the whole cause chain: no address or code may reach the logs
            // (ADR-0026).
            throw new MailDeliveryException(
                    "The email could not be sent: " + e.getClass().getName());
        }
    }
}
