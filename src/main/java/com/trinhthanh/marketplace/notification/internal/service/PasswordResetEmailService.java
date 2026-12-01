package com.trinhthanh.marketplace.notification.internal.service;

import com.trinhthanh.marketplace.notification.internal.integration.MailSender;
import com.trinhthanh.marketplace.notification.internal.integration.OutgoingMail;
import com.trinhthanh.marketplace.user.PasswordResetRequestedEvent;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/**
 * Sends the Reset link email. Delivery of the event is at least once, so a crash after the send may send the same
 * email again, with the same link; that is accepted (ADR-0026). A failed send throws, so the publication stays
 * incomplete and is tried again. The token, the link and the address are never logged.
 */
@Slf4j
@Service
public class PasswordResetEmailService {

    private final MailSender sender;
    private final MailTemplates templates;
    private final ResetLinks links;
    private final Clock clock;

    PasswordResetEmailService(MailSender sender, MailTemplates templates, ResetLinks links, Clock clock) {
        this.sender = sender;
        this.templates = templates;
        this.links = links;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(PasswordResetRequestedEvent event) {
        long minutes = Math.max(
                1, (Duration.between(clock.instant(), event.expiresAt()).toSeconds() + 59) / 60);
        String link = links.linkFor(event.token());
        MailTemplates.Rendered body = templates.render("password-reset", Map.of("link", link, "minutes", minutes));
        sender.send(new OutgoingMail(event.email(), "Đặt lại mật khẩu của bạn", body.text(), body.html()));
        // Nothing from the event goes in the log: not the token, not the address, and the analyser treats an event as
        // tainted.
        log.info("Password reset email sent");
    }
}
