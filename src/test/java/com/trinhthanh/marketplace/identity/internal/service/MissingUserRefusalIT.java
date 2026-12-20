package com.trinhthanh.marketplace.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.service.auth.AccountService;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** A User whose row is gone keeps the answers the writes gave before the single lock route. */
@IntegrationTest
class MissingUserRefusalIT {

    private final AccountService accounts;
    private final SellerRegistrationService sellers;

    MissingUserRefusalIT(AccountService accounts, SellerRegistrationService sellers) {
        this.accounts = accounts;
        this.sellers = sellers;
    }

    @Test
    @DisplayName("Sign-in of a User who is gone answers IDENTITY_INVALID_CREDENTIALS, like an unknown email")
    void signInAnswersInvalidCredentials() {
        UserId missing = new UserId(UUID.randomUUID());

        assertThatThrownBy(() -> accounts.signIn(missing, "hash", Set.of(), null))
                .isInstanceOfSatisfying(
                        DomainException.class,
                        e -> assertThat(e.code()).isEqualTo(IdentityErrorCode.IDENTITY_INVALID_CREDENTIALS));
    }

    @Test
    @DisplayName("Seller registration of a User who is gone answers IDENTITY_ACCOUNT_SUSPENDED")
    void sellerRegistrationAnswersSuspended() {
        UserId missing = new UserId(UUID.randomUUID());

        assertThatThrownBy(() -> sellers.register(missing, new SessionId(UUID.randomUUID())))
                .isInstanceOfSatisfying(
                        DomainException.class,
                        e -> assertThat(e.code()).isEqualTo(IdentityErrorCode.IDENTITY_ACCOUNT_SUSPENDED));
    }
}
