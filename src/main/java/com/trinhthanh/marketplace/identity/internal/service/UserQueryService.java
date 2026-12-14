package com.trinhthanh.marketplace.identity.internal.service;

import com.trinhthanh.marketplace.identity.api.IdentityApi;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Answers other modules' questions about a User ({@link IdentityApi}). */
@Service
@Transactional(readOnly = true)
public class UserQueryService implements IdentityApi {

    private final UserRepository users;

    public UserQueryService(UserRepository users) {
        this.users = users;
    }

    @Override
    public boolean isEmailVerified(UserId userId) {
        return users.existsByIdAndEmailVerifiedAtIsNotNull(userId.value());
    }
}
