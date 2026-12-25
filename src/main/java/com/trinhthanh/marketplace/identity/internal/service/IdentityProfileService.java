package com.trinhthanh.marketplace.identity.internal.service;

import com.trinhthanh.marketplace.identity.event.UserDisplayNameChangedEvent;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.profile.ProfileApi;
import com.trinhthanh.marketplace.identity.profileread.ProfileReadApi;
import com.trinhthanh.marketplace.identity.profileread.ProfileView;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The Profile on the {@code users} row, ({@link ProfileApi} for {@code user}, {@link ProfileReadApi} for any module). */
@Service
public class IdentityProfileService implements ProfileApi, ProfileReadApi {

    private final UserRepository users;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public IdentityProfileService(UserRepository users, Clock clock, ApplicationEventPublisher events) {
        this.users = users;
        this.clock = clock;
        this.events = events;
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
        String name = displayName.strip();
        Instant now = Instant.now(clock);
        if (users.updateDisplayName(userId.value(), name, now) > 0) {
            events.publishEvent(new UserDisplayNameChangedEvent(userId, name, now));
        } else if (!users.existsById(userId.value())) {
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
