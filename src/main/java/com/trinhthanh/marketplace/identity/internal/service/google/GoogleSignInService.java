package com.trinhthanh.marketplace.identity.internal.service.google;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.internal.integration.GoogleIdToken;
import com.trinhthanh.marketplace.identity.internal.integration.GoogleIdTokenVerifier;
import com.trinhthanh.marketplace.identity.internal.integration.exception.GoogleKeysUnavailableException;
import com.trinhthanh.marketplace.identity.internal.integration.exception.GoogleTokenRejectedException;
import com.trinhthanh.marketplace.identity.internal.service.auth.AuthRateLimit;
import com.trinhthanh.marketplace.identity.internal.service.google.GoogleIdTokenRules.GoogleIdentity;
import com.trinhthanh.marketplace.identity.internal.service.session.IssuedTokens;
import com.trinhthanh.marketplace.platform.api.NamedLimitApi;
import com.trinhthanh.marketplace.platform.api.RateLimitApi;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Google sign-in (ADR-0028): checks the ID token, then signs in, or creates, the User of its Google account. Not
 * transactional on purpose: two first sign-ins that race are decided by the unique constraints, and the loser's
 * transaction fails here, outside it, where the winner's User can be read.
 */
@Service
public class GoogleSignInService {

    private static final Logger LOG = LoggerFactory.getLogger(GoogleSignInService.class);

    private final NamedLimitApi ipLimit;
    private final GoogleIdTokenVerifier verifier;
    private final GoogleClientIds clientIds;
    private final GoogleAccountService accounts;
    private final Clock clock;

    public GoogleSignInService(
            RateLimitApi rateLimits,
            GoogleIdTokenVerifier verifier,
            GoogleClientIds clientIds,
            GoogleAccountService accounts,
            Clock clock) {
        this.ipLimit = rateLimits.limit(AuthRateLimit.GOOGLE_IP.configName());
        this.verifier = verifier;
        this.clientIds = clientIds;
        this.accounts = accounts;
        this.clock = clock;
    }

    /** The per-IP limit is taken before the token is read, so a rejected token uses up the allowance too. */
    public IssuedTokens signIn(String idToken, @Nullable String userAgent, String clientIp) {
        ipLimit.take(clientIp);
        GoogleIdToken token = verify(idToken);
        GoogleIdentity who = GoogleIdTokenRules.identityOf(token, clientIds.allowed(), clock.instant());
        try {
            return accounts.signIn(who.subject(), who.email(), who.displayName(), userAgent);
        } catch (DataIntegrityViolationException e) {
            // A parallel first sign-in won the unique constraint. Try again as what we now are: a returning User,
            // or, if the winner took the email with another Google account, a conflict.
            try {
                return accounts.signIn(who.subject(), who.email(), who.displayName(), userAgent);
            } catch (DataIntegrityViolationException again) {
                throw GoogleAccountService.accountConflict();
            }
        }
    }

    private GoogleIdToken verify(String idToken) {
        try {
            return verifier.verify(idToken);
        } catch (GoogleTokenRejectedException e) {
            throw GoogleIdTokenRules.invalid("signature");
        } catch (GoogleKeysUnavailableException e) {
            LOG.warn("Google's signing keys cannot be fetched", e);
            throw new DomainException(IdentityErrorCode.IDENTITY_GOOGLE_UNAVAILABLE);
        }
    }
}
