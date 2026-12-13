package com.trinhthanh.marketplace.identity.internal.service;

import com.trinhthanh.marketplace.identity.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.ProfileApi;
import com.trinhthanh.marketplace.identity.ProfileView;
import com.trinhthanh.marketplace.identity.UserId;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The Profile on the {@code users} row, for {@code user} ({@link ProfileApi}). */
@Service
public class IdentityProfileService implements ProfileApi {

    private final UserRepository users;
    private final Clock clock;

    public IdentityProfileService(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileView profileOf(UserId userId) {
        return users.findById(userId.value())
                .map(user -> new ProfileView(user.getDisplayName(), user.getAvatarImageId()))
                .orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_USER_NOT_FOUND));
    }

    @Override
    @Transactional
    public void rename(UserId userId, String displayName) {
        if (users.updateDisplayName(userId.value(), displayName.strip(), Instant.now(clock)) == 0) {
            throw new DomainException(IdentityErrorCode.IDENTITY_USER_NOT_FOUND);
        }
    }

    @Override
    @Transactional
    public void changeAvatar(UserId userId, @Nullable UUID imageId) {
        if (users.updateAvatarImageId(userId.value(), imageId, Instant.now(clock)) == 0) {
            throw new DomainException(IdentityErrorCode.IDENTITY_USER_NOT_FOUND);
        }
    }
}
