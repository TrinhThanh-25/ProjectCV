package com.trinhthanh.marketplace.notification.internal.service;

import com.trinhthanh.marketplace.identity.event.EmailChangeRequestedEvent;
import com.trinhthanh.marketplace.identity.event.EmailVerificationRequestedEvent;
import com.trinhthanh.marketplace.identity.event.PasswordResetRequestedEvent;
import com.trinhthanh.marketplace.identity.event.UserEmailChangedEvent;
import com.trinhthanh.marketplace.notification.internal.integration.OutgoingMail;
import com.trinhthanh.marketplace.notification.internal.integration.SmtpMailSender;
import java.time.Clock;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/**
 * Sends the account emails: the Verification code, the Reset link, the Email change code and the Email change notice.
 * Delivery of each event is at least once, so a crash after the send may send the same email again, with the same
 * code or link; that is accepted (ADR-0026). A failed send throws, so the publication stays incomplete and is tried
 * again. Codes, tokens, links and addresses are never logged.
 */
@Slf4j
@Service
public class AuthEmailService {

    private final SmtpMailSender sender;
    private final MailTemplates templates;
    private final ResetLinks links;
    private final Clock clock;

    AuthEmailService(SmtpMailSender sender, MailTemplates templates, ResetLinks links, Clock clock) {
        this.sender = sender;
        this.templates = templates;
        this.links = links;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(EmailVerificationRequestedEvent event) {
        long minutes = ExpiryMinutes.until(event.expiresAt(), clock);
        MailTemplates.Rendered body =
                templates.render("verification-code", Map.of("code", event.code(), "minutes", minutes));
        sender.send(new OutgoingMail(event.email(), "Mã xác minh email của bạn", body.text(), body.html()));
        // Nothing from an event goes in the log: not the code, not the address, and the analyser treats an event as
        // tainted.
        log.info("Verification code email sent");
    }

    @ApplicationModuleListener
    void on(PasswordResetRequestedEvent event) {
        long minutes = ExpiryMinutes.until(event.expiresAt(), clock);
        String link = links.linkFor(event.token());
        MailTemplates.Rendered body = templates.render("password-reset", Map.of("link", link, "minutes", minutes));
        sender.send(new OutgoingMail(event.email(), "Đặt lại mật khẩu của bạn", body.text(), body.html()));
        log.info("Password reset email sent");
    }

    @ApplicationModuleListener
    void on(EmailChangeRequestedEvent event) {
        long minutes = ExpiryMinutes.until(event.expiresAt(), clock);
        MailTemplates.Rendered body =
                templates.render("email-change-code", Map.of("code", event.code(), "minutes", minutes));
        sender.send(new OutgoingMail(event.pendingEmail(), "Mã xác minh email mới của bạn", body.text(), body.html()));
        log.info("Email change code email sent");
    }

    /**
     * Tells the old address its email was changed, from the event's own fields: it never reads the Recipient
     * directory. The new address is shown masked and the notice carries no link, so it cannot be used to take the
     * account over.
     */
    @ApplicationModuleListener
    void on(UserEmailChangedEvent event) {
        MailTemplates.Rendered body =
                templates.render("email-change-notice", Map.of("newEmail", mask(event.newEmail())));
        sender.send(
                new OutgoingMail(event.oldEmail(), "Email tài khoản của bạn đã được đổi", body.text(), body.html()));
        log.info("Email change notice sent");
    }

    /** {@code an.nguyen@example.com} becomes {@code a***@example.com}. */
    static String mask(String email) {
        int at = email.indexOf('@');
        if (at < 1) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
