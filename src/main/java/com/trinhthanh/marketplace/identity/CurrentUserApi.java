package com.trinhthanh.marketplace.identity;

import java.util.Set;

/** The authenticated caller. Implemented by {@code identity}. */
public interface CurrentUserApi {

    UserId id();

    Set<Role> roles();

    /** The Session this access token belongs to (the {@code sid} claim). */
    SessionId sessionId();

    default boolean hasRole(Role role) {
        return roles().contains(role);
    }
}
