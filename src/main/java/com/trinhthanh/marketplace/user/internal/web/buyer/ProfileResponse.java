package com.trinhthanh.marketplace.user.internal.web.buyer;

import com.trinhthanh.marketplace.identity.ProfileView;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The caller's Profile. The email is not part of it (CONTEXT.md: Profile). {@code avatar} is null while there is none. */
public record ProfileResponse(String displayName, @Nullable ImageResponse avatar) {

    /** The Avatar's URLs come from {@code shared}, never from {@code media} (ADR-0030). */
    static ProfileResponse from(ProfileView view, ImageUrls imageUrls) {
        UUID avatarImageId = view.avatarImageId();
        return new ProfileResponse(view.displayName(), avatarImageId == null ? null : imageUrls.of(avatarImageId));
    }
}
