package com.trinhthanh.marketplace.user.internal.web.buyer.response;

import com.trinhthanh.marketplace.identity.profileread.ProfileView;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import org.jspecify.annotations.Nullable;

/** The caller's Profile. The email is not part of it (CONTEXT.md: Profile). {@code avatar} is null while there is none. */
public record ProfileResponse(String displayName, @Nullable ImageResponse avatar) {

    /** The Avatar's URLs come from {@code shared}, never from {@code media} (ADR-0030). */
    public static ProfileResponse from(ProfileView view, ImageUrls imageUrls) {
        return new ProfileResponse(view.displayName(), imageUrls.ofNullable(view.avatarImageId()));
    }
}
