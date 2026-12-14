package com.trinhthanh.marketplace.notification.internal.service;

import com.trinhthanh.marketplace.identity.event.UserDisplayNameChangedEvent;
import com.trinhthanh.marketplace.identity.event.UserEmailChangedEvent;
import com.trinhthanh.marketplace.identity.event.UserRegisteredEvent;
import com.trinhthanh.marketplace.notification.internal.repository.RecipientRepository;
import java.time.Clock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/**
 * Keeps the Recipient directory up to date from {@code identity}'s events. Delivery is at least once: registration only
 * creates the entry, and each change event sets only its own field, so a repeated or late event leaves the row as it is.
 */
@Slf4j
@Service
public class RecipientDirectoryService {

    private final RecipientRepository recipients;
    private final Clock clock;

    RecipientDirectoryService(RecipientRepository recipients, Clock clock) {
        this.recipients = recipients;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(UserRegisteredEvent event) {
        recipients.insertIfAbsent(event.userId().value(), event.email(), event.displayName(), clock.instant());
    }

    /**
     * Sets only the name, so redelivery changes nothing and an older event delivered late wins until the next change
     * (accepted: the name is used only in greetings). A missing entry is not created: it is a delivery gap.
     */
    @ApplicationModuleListener
    void on(UserDisplayNameChangedEvent event) {
        if (recipients.updateDisplayName(event.userId().value(), event.displayName(), clock.instant()) == 0) {
            log.warn(
                    "Recipient directory has no entry for user {}: display name not updated",
                    event.userId().value());
        }
    }

    /** Sets only the email. A missing entry is not created: it is a delivery gap. */
    @ApplicationModuleListener
    void on(UserEmailChangedEvent event) {
        if (recipients.updateEmail(event.userId().value(), event.newEmail(), clock.instant()) == 0) {
            log.warn(
                    "Recipient directory has no entry for user {}: email not updated",
                    event.userId().value());
        }
    }
}
