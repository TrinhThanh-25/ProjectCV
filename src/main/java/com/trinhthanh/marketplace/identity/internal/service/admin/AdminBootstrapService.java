package com.trinhthanh.marketplace.identity.internal.service.admin;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Makes the configured emails Admins. The grant is an {@code INSERT ... ON CONFLICT DO NOTHING}, so a repeat, or two
 * instances starting together, leave one role row. Only an ACTIVE User with a verified email is granted, and nothing
 * here ever removes a role (security.md#authorization).
 */
@Service
public class AdminBootstrapService {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapService.class);

    private final AdminEmails adminEmails;
    private final UserRepository users;

    public AdminBootstrapService(AdminEmails adminEmails, UserRepository users) {
        this.adminEmails = adminEmails;
        this.users = users;
    }

    /** At startup, grants every User already on the list. */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void grantAtStartup() {
        grantListed();
    }

    /** Grants every ACTIVE, verified User on the configured list. */
    @Transactional
    public void grantAll() {
        grantListed();
    }

    // Not transactional: both entry points are, and a call on this would not meet the proxy (transactions.md).
    private void grantListed() {
        if (adminEmails.values().isEmpty()) {
            return;
        }
        int granted = users.grantAdminToVerified(adminEmails.values());
        if (granted > 0) {
            log.info("Granted ADMIN to {} User(s) from the bootstrap list", granted);
        }
    }

    /** Runs the same check for one User. Joins the caller's transaction, so the grant commits with the verification. */
    @Transactional
    public void grantIfListed(UserId userId) {
        if (adminEmails.values().isEmpty()) {
            return;
        }
        if (users.grantAdminToVerifiedUser(userId.value(), adminEmails.values()) > 0) {
            log.info("Granted ADMIN to User {} from the bootstrap list", userId.value());
        }
    }
}
