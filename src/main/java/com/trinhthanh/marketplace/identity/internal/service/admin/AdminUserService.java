package com.trinhthanh.marketplace.identity.internal.service.admin;

import com.trinhthanh.marketplace.identity.api.Role;
import com.trinhthanh.marketplace.identity.event.UserReinstatedEvent;
import com.trinhthanh.marketplace.identity.event.UserSuspendedEvent;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.User;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
import com.trinhthanh.marketplace.identity.internal.service.verification.EmailChangeWriter;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What an Admin does to another User: suspend and reinstate. Each method is one transaction, so the status, the revoked
 * Sessions and the event commit together. The reason and the email are never logged.
 */
@Service
public class AdminUserService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserService.class);

    private final UserRepository users;
    private final SessionService sessions;
    private final EmailChangeWriter emailChangeCodes;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public AdminUserService(
            UserRepository users,
            SessionService sessions,
            EmailChangeWriter emailChangeCodes,
            ApplicationEventPublisher events,
            Clock clock) {
        this.users = users;
        this.sessions = sessions;
        this.emailChangeCodes = emailChangeCodes;
        this.events = events;
        this.clock = clock;
    }

    /** Stops the User signing in and revokes every one of their Sessions. {@code reason} is already trimmed. */
    @Transactional
    public void suspend(UserId admin, UserId target, String reason) {
        // The Pending email row goes first: a proof locks it before the User row, so this takes the locks in the same
        // order and cannot deadlock with one (concurrency.md). A refusal below rolls the deletion back.
        emailChangeCodes.discard(target);
        // "Not an Admin" is a condition a Bootstrap grant can change, so the row is locked before the roles are read
        // (concurrency.md#conditional-updates). The grant takes a share lock on the same row: an open grant makes this
        // wait and then see the role; an open suspend makes the grant wait and then skip the suspended User.
        if (users.lockById(target.value()).isEmpty()) {
            throw notFound();
        }
        User user = users.findWithRolesById(target.value()).orElseThrow(AdminUserService::notFound);
        // The caller is an Admin too, so they are refused like any other.
        if (user.roles().contains(Role.ADMIN)) {
            throw new DomainException(IdentityErrorCode.IDENTITY_ADMIN_NOT_SUSPENDABLE);
        }
        Instant now = clock.instant();
        // The guard is in the UPDATE: of two Admins suspending at once, one gets the row and the other a 409.
        if (users.suspend(target.value(), reason, now) == 0) {
            throw new DomainException(IdentityErrorCode.IDENTITY_ALREADY_SUSPENDED);
        }
        sessions.revokeAll(target);
        events.publishEvent(new UserSuspendedEvent(target, now));
        log.info("User {} suspended by {}", target.value(), admin.value());
    }

    /** Lets a suspended User sign in again. Their Sessions stay revoked and any Login lockout stays. */
    @Transactional
    public void reinstate(UserId admin, UserId target) {
        if (!users.existsById(target.value())) {
            throw notFound();
        }
        Instant now = clock.instant();
        if (users.reinstate(target.value(), now) == 0) {
            throw new DomainException(IdentityErrorCode.IDENTITY_NOT_SUSPENDED);
        }
        events.publishEvent(new UserReinstatedEvent(target, now));
        log.info("User {} reinstated by {}", target.value(), admin.value());
    }

    private static DomainException notFound() {
        return new DomainException(IdentityErrorCode.IDENTITY_USER_NOT_FOUND);
    }
}
