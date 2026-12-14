package com.trinhthanh.marketplace.identity.internal.integration;

import com.trinhthanh.marketplace.identity.internal.integration.exception.GoogleKeysUnavailableException;
import com.trinhthanh.marketplace.identity.internal.integration.exception.GoogleTokenRejectedException;

/** Checks the signature of a Google ID token against Google's published signing keys. */
public interface GoogleIdTokenVerifier {

    /**
     * Returns the claims of an ID token that one of Google's published keys signed.
     *
     * @throws GoogleTokenRejectedException when the token is malformed, or no published key signed it
     * @throws GoogleKeysUnavailableException when Google's keys can't be fetched and none is cached
     */
    GoogleIdToken verify(String idToken);
}
