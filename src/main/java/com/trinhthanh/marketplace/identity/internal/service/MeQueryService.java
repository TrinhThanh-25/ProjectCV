package com.trinhthanh.marketplace.identity.internal.service;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.repository.EmailChangeCodeRepository;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the caller's User view. */
@Service
@Transactional(readOnly = true)
public class MeQueryService {

    private final UserRepository users;

    private final EmailChangeCodeRepository emailChanges;
    private final Clock clock;

    public MeQueryService(UserRepository users, EmailChangeCodeRepository emailChanges, Clock clock) {
        this.users = users;
        this.emailChanges = emailChanges;
        this.clock = clock;
    }

    public UserView viewOf(UserId userId) {
        return users.findWithRolesById(userId.value())
                .map(user -> new UserView(
                        user.getId(),
                        user.getEmail(),
                        user.isEmailVerified(),
                        emailChanges
                                .findLivePendingEmail(user.getId(), clock.instant())
                                .orElse(null),
                        user.roles().stream().sorted().toList(),
                        user.getCreatedAt()))
                .orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_USER_NOT_FOUND));
    }
}
