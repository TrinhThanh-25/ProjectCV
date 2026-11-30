package com.trinhthanh.marketplace.shared.security;

import com.trinhthanh.marketplace.shared.id.SessionId;
import com.trinhthanh.marketplace.shared.id.UserId;
import java.util.Set;

/** The authenticated caller. Implemented by {@code platform}. */
public interface CurrentUser {

    UserId id();

    Set<Role> roles();

    /** The Session this access token belongs to (the {@code sid} claim). */
    SessionId sessionId();

    default boolean hasRole(Role role) {
        return roles().contains(role);
    }
}
