package com.trinhthanh.marketplace.identity.internal.service;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.session.IssuedTokens;
import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
import com.trinhthanh.marketplace.shared.error.DomainException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Seller registration (ADR-0011): grants {@code SELLER} and reissues the caller's Session tokens, in one transaction. */
@Service
public class SellerRegistrationService {

    private static final Logger log = LoggerFactory.getLogger(SellerRegistrationService.class);

    private final UserRepository users;
    private final SessionService sessions;
    private final UserLocks locks;

    public SellerRegistrationService(UserRepository users, SessionService sessions, UserLocks locks) {
        this.users = users;
        this.sessions = sessions;
        this.locks = locks;
    }

    /** Safe to repeat: a User who is already a Seller keeps their one role row and gets fresh tokens. */
    @Transactional
    public IssuedTokens register(UserId userId, SessionId sessionId) {
        // A User who is gone answers as suspended, as the old lock-if-active query did.
        locks.tryLock(userId.value())
                .orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_ACCOUNT_SUSPENDED))
                .requireActive();
        // Zero rows is an unverified email, or a repeat that found the role in place: only the first is a refusal.
        if (users.grantSellerIfVerified(userId.value()) == 0
                && !users.existsByIdAndEmailVerifiedAtIsNotNull(userId.value())) {
            throw new DomainException(IdentityErrorCode.IDENTITY_EMAIL_NOT_VERIFIED);
        }
        IssuedTokens tokens = sessions.reissue(userId, sessionId);
        log.info("User {} registered as a Seller", userId.value());
        return tokens;
    }
}
