package com.trinhthanh.marketplace.identity.internal.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.identity.api.Role;
import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

class SecurityContextCurrentUserTest {

    private final SecurityContextCurrentUser currentUser = new SecurityContextCurrentUser();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Reads the caller's ID and roles from the authenticated access token")
    void readsTheCaller() {
        // given
        UserId id = new UserId(UUID.randomUUID());
        SessionId session = new SessionId(UUID.randomUUID());
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(id.value().toString())
                .issuedAt(TestInfrastructure.NOW)
                .build();
        SecurityContextHolder.getContext()
                .setAuthentication(new AccessTokenAuthentication(jwt, id, Set.of(Role.SELLER, Role.BUYER), session));

        // when / then
        assertThat(currentUser.id()).isEqualTo(id);
        assertThat(currentUser.roles()).containsExactlyInAnyOrder(Role.SELLER, Role.BUYER);
        assertThat(currentUser.sessionId()).isEqualTo(session);
        assertThat(currentUser.hasRole(Role.SELLER)).isTrue();
        assertThat(currentUser.hasRole(Role.ADMIN)).isFalse();
    }

    @Test
    @DisplayName("Asking for the caller with nobody authenticated is an authentication failure")
    void failsWithoutAnAuthentication() {
        // when / then
        assertThatThrownBy(currentUser::id).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
        assertThatThrownBy(currentUser::roles).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
        assertThatThrownBy(currentUser::sessionId).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    @Test
    @DisplayName("An authentication that did not come from an access token is not a caller")
    void failsForOtherAuthentications() {
        // given
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken("someone", "secret", "ROLE_BUYER"));

        // when / then
        assertThatThrownBy(currentUser::id).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }
}
