package com.trinhthanh.marketplace.notification.internal.service;

import com.trinhthanh.marketplace.identity.event.EmailVerificationRequestedEvent;
import com.trinhthanh.marketplace.notification.internal.integration.MailSender;
import com.trinhthanh.marketplace.notification.internal.integration.OutgoingMail;
import java.time.Clock;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/**
 * Sends the Verification code email. Delivery of the event is at least once, so a crash after the send may send the same
 * email again, with the same code; that is accepted (ADR-0026). A failed send throws, so the publication stays
 * incomplete and is tried again. The code and the address are never logged.
 */
@Slf4j
@Service
public class VerificationEmailService {

    private final MailSender sender;
    private final MailTemplates templates;
    private final Clock clock;

    VerificationEmailService(MailSender sender, MailTemplates templates, Clock clock) {
        this.sender = sender;
        this.templates = templates;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(EmailVerificationRequestedEvent event) {
        long minutes = ExpiryMinutes.until(event.expiresAt(), clock);
        MailTemplates.Rendered body =
                templates.render("verification-code", Map.of("code", event.code(), "minutes", minutes));
        sender.send(new OutgoingMail(event.email(), "Mã xác minh email của bạn", body.text(), body.html()));
        // Nothing from the event goes in the log: not the code, not the address, and the analyser treats an event as
        // tainted.
        log.info("Verification code email sent");
    }
}
