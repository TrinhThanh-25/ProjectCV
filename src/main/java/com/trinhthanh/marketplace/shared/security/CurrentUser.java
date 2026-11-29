package com.trinhthanh.marketplace.shared.security;

import com.trinhthanh.marketplace.shared.id.UserId;
import java.util.Set;

/** The authenticated caller. Implemented by {@code platform}. */
public interface CurrentUser {

    UserId id();

    Set<Role> roles();

    default boolean hasRole(Role role) {
        return roles().contains(role);
    }
}
