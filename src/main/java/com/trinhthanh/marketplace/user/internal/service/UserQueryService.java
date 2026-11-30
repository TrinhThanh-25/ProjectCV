package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.user.UserApi;
import com.trinhthanh.marketplace.user.internal.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Answers other modules' questions about a User ({@link UserApi}). */
@Service
@Transactional(readOnly = true)
public class UserQueryService implements UserApi {

    private final UserRepository users;

    public UserQueryService(UserRepository users) {
        this.users = users;
    }

    @Override
    public boolean isEmailVerified(UserId userId) {
        return users.existsByIdAndEmailVerifiedAtIsNotNull(userId.value());
    }
}
