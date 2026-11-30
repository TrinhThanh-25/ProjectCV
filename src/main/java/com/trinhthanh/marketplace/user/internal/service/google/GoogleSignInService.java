package com.trinhthanh.marketplace.user.internal.service.google;

import com.trinhthanh.marketplace.user.internal.integration.GoogleIdToken;
import com.trinhthanh.marketplace.user.internal.integration.GoogleIdTokenVerifier;
import com.trinhthanh.marketplace.user.internal.integration.GoogleTokenRejectedException;
import com.trinhthanh.marketplace.user.internal.service.google.GoogleIdTokenRules.GoogleIdentity;
import com.trinhthanh.marketplace.user.internal.service.session.IssuedTokens;
import java.time.Clock;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Google sign-in (ADR-0028): checks the ID token, then signs in, or creates, the User of its Google account. Not
 * transactional on purpose: two first sign-ins that race are decided by the unique constraints, and the loser's
 * transaction fails here, outside it, where the winner's User can be read.
 */
@Service
public class GoogleSignInService {

    private final GoogleIdTokenVerifier verifier;
    private final GoogleClientIds clientIds;
    private final GoogleAccountService accounts;
    private final Clock clock;

    public GoogleSignInService(
            GoogleIdTokenVerifier verifier, GoogleClientIds clientIds, GoogleAccountService accounts, Clock clock) {
        this.verifier = verifier;
        this.clientIds = clientIds;
        this.accounts = accounts;
        this.clock = clock;
    }

    /** Checks the ID token, then signs in or creates the User of its Google account. */
    public IssuedTokens signIn(String idToken, @Nullable String userAgent, String clientIp) {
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
        }
    }
}
