package com.trinhthanh.marketplace.notification.internal.service;

import com.trinhthanh.marketplace.identity.UserRegisteredEvent;
import com.trinhthanh.marketplace.notification.internal.repository.RecipientRepository;
import java.time.Clock;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/**
 * Keeps the Recipient directory up to date from {@code identity}'s events. Delivery is at least once, so the write is an
 * upsert on the User: the same event twice leaves one row.
 */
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
        recipients.upsert(event.userId().value(), event.email(), event.displayName(), clock.instant());
    }
}
