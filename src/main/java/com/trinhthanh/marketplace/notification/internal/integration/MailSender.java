package com.trinhthanh.marketplace.notification.internal.integration;

import com.trinhthanh.marketplace.notification.internal.integration.exception.MailDeliveryException;

/** The port for sending an email, so services never touch a mail client (architecture.md rule 18). */
public interface MailSender {

    /**
     * Sends the mail.
     *
     * @throws MailDeliveryException when it cannot be sent, so the caller's work stays undone and is retried
     */
    void send(OutgoingMail mail);
}
