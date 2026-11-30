package com.trinhthanh.marketplace.platform;

import com.trinhthanh.marketplace.shared.id.SessionId;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.shared.security.Role;
import java.util.Set;

/**
 * Issues the access token (security.md#access-token). {@code platform} owns the signing keys and the verification of
 * the token, so the format has one home. The {@code user} module decides who gets a token, and calls this to mint it.
 */
public interface AccessTokenApi {

    IssuedAccessToken issue(UserId userId, Set<Role> roles, SessionId sessionId);
}
