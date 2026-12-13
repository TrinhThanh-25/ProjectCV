package com.trinhthanh.marketplace.user.internal.web.buyer;

import com.trinhthanh.marketplace.identity.ProfileView;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import org.jspecify.annotations.Nullable;

/** The caller's Profile. The email is not part of it (CONTEXT.md: Profile). {@code avatar} is null while there is none. */
public record ProfileResponse(String displayName, @Nullable ImageResponse avatar) {

    static ProfileResponse from(ProfileView view) {
        // The Avatar is set from the avatar ticket on, so there is no Image to show yet.
        return new ProfileResponse(view.displayName(), null);
    }
}
