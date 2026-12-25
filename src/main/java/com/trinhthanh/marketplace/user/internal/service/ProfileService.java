package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.profile.ProfileApi;
import com.trinhthanh.marketplace.identity.profileread.ProfileReadApi;
import com.trinhthanh.marketplace.identity.profileread.ProfileView;
import com.trinhthanh.marketplace.media.api.MediaApi;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The caller's Profile. {@code identity} stores it; this module owns its endpoints ({@link ProfileApi}). */
@Service
public class ProfileService {

    private final ProfileApi profiles;
    private final ProfileReadApi reads;
    private final MediaApi media;

    public ProfileService(ProfileApi profiles, ProfileReadApi reads, MediaApi media) {
        this.profiles = profiles;
        this.reads = reads;
        this.media = media;
    }

    @Transactional(readOnly = true)
    public ProfileView profileOf(UserId userId) {
        return reads.profileOf(userId);
    }

    /**
     * Sets the caller's Avatar to one of their own confirmed Images and returns their Profile. {@code media} refuses an
     * Image that is unknown, someone else's or PENDING with one code, and nothing is stored then. A confirmed Image is
     * never deleted or unconfirmed, so it cannot go stale between the check and the write.
     */
    @Transactional
    public ProfileView setAvatar(UserId userId, UUID imageId) {
        media.requireUsable(Set.of(imageId), userId.value());
        profiles.changeAvatar(userId, imageId);
        return reads.profileOf(userId);
    }

    /** Removes the caller's Avatar, also when there is none. The Image is kept. */
    @Transactional
    public void removeAvatar(UserId userId) {
        profiles.changeAvatar(userId, null);
    }

    /** Renames the caller and returns their Profile. The last write wins. */
    @Transactional
    public ProfileView rename(UserId userId, String displayName) {
        profiles.rename(userId, displayName);
        return reads.profileOf(userId);
    }
}
