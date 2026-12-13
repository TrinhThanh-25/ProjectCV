package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.identity.ProfileApi;
import com.trinhthanh.marketplace.identity.ProfileView;
import com.trinhthanh.marketplace.identity.UserId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The caller's Profile. {@code identity} stores it; this module owns its endpoints ({@link ProfileApi}). */
@Service
public class ProfileService {

    private final ProfileApi profiles;

    public ProfileService(ProfileApi profiles) {
        this.profiles = profiles;
    }

    @Transactional(readOnly = true)
    public ProfileView profileOf(UserId userId) {
        return profiles.profileOf(userId);
    }

    /** Renames the caller and returns their Profile. The last write wins. */
    @Transactional
    public ProfileView rename(UserId userId, String displayName) {
        profiles.rename(userId, displayName);
        return profiles.profileOf(userId);
    }
}
