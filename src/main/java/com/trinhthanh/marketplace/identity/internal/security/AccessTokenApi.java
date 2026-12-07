package com.trinhthanh.marketplace.identity.internal.security;

import com.trinhthanh.marketplace.identity.Role;
import com.trinhthanh.marketplace.identity.SessionId;
import com.trinhthanh.marketplace.identity.UserId;
import java.util.Set;

/**
 * Issues the access token (security.md#access-token). {@code platform} owns the signing keys and the verification of
 * the token, so the format has one home. The {@code user} module decides who gets a token, and calls this to mint it.
 */
public interface AccessTokenApi {

    /**
     * Mints a signed access token for a User's Session.
     *
     * <p>The token is an RS256 JWT, valid for 15 minutes, signed with the active key and carrying the issuer, the User
     * as {@code sub}, the {@code roles} and the Session as {@code sid}. It holds no email or other personal data.
     * Nothing is stored, so the token cannot be revoked before it expires. A refresh issues a new one.
     *
     * @param userId the User the token is for
     * @param roles the roles the token carries, as the caller knows them now
     * @param sessionId the Session the token belongs to
     * @return the signed token and when it expires
     */
    IssuedAccessToken issue(UserId userId, Set<Role> roles, SessionId sessionId);
}
