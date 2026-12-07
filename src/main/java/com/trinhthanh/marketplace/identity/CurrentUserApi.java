package com.trinhthanh.marketplace.identity;

import java.util.Set;

/** The authenticated caller. Implemented by {@code identity}. */
public interface CurrentUserApi {

    /** The caller's User ID (the {@code sub} claim). */
    UserId id();

    /** The Roles the access token carries. */
    Set<Role> roles();

    /** The Session this access token belongs to (the {@code sid} claim). */
    SessionId sessionId();

    /** Whether the access token carries the Role. */
    default boolean hasRole(Role role) {
        return roles().contains(role);
    }
}
