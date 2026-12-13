package com.trinhthanh.marketplace.identity.internal.service;

import com.trinhthanh.marketplace.identity.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.UserId;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the caller's User view. */
@Service
@Transactional(readOnly = true)
public class MeQueryService {

    private final UserRepository users;

    public MeQueryService(UserRepository users) {
        this.users = users;
    }

    public UserView viewOf(UserId userId) {
        return users.findWithRolesById(userId.value())
                .map(user -> new UserView(
                        user.getId(),
                        user.getEmail(),
                        user.isEmailVerified(),
                        null,
                        user.roles().stream().sorted().toList(),
                        user.getCreatedAt()))
                .orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_USER_NOT_FOUND));
    }
}
