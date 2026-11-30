package com.trinhthanh.marketplace.platform.internal.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.shared.security.Role;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

class AccessTokenConverterTest {

    private static final UUID SESSION = UUID.randomUUID();

    private final AccessTokenConverter converter = new AccessTokenConverter();

    private static Jwt.Builder jwt() {
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .claim("sid", SESSION.toString())
                .issuedAt(Instant.parse("2026-11-29T10:15:30Z"))
                .expiresAt(Instant.parse("2026-11-29T10:30:30Z"));
    }

    @Test
    @DisplayName("The subject is the user ID and the roles claim holds the roles, granted as ROLE_ authorities")
    void convertsSubjectAndRoles() {
        // given
        UUID id = UUID.randomUUID();
        Jwt token = jwt().subject(id.toString())
                .claim("roles", List.of("BUYER", "SELLER"))
                .build();

        // when
        AccessTokenAuthentication authentication = converter.convert(token);

        // then
        assertThat(authentication.userId().value()).isEqualTo(id);
        assertThat(authentication.sessionId().value()).isEqualTo(SESSION);
        assertThat(authentication.roles()).containsExactlyInAnyOrder(Role.BUYER, Role.SELLER);
        assertThat(authentication.getAuthorities())
                .extracting(Object::toString)
                .containsExactlyInAnyOrder("ROLE_BUYER", "ROLE_SELLER");
        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getName()).isEqualTo(id.toString());
        assertThat(authentication.getTokenAttributes()).containsEntry("sub", id.toString());
    }

    @Test
    @DisplayName("A token with no roles claim has no roles")
    void absentRolesMeansNone() {
        // when
        AccessTokenAuthentication authentication =
                converter.convert(jwt().subject(UUID.randomUUID().toString()).build());

        // then
        assertThat(authentication.roles()).isEmpty();
        assertThat(authentication.getAuthorities()).isEmpty();
    }

    @Test
    @DisplayName("A token without a subject is rejected as an invalid bearer token")
    void rejectsMissingSubject() {
        // when / then
        assertThatThrownBy(
                        () -> converter.convert(jwt().claim("roles", List.of()).build()))
                .isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    @DisplayName("A subject that is not a UUID is rejected")
    void rejectsNonUuidSubject() {
        // when / then
        assertThatThrownBy(() -> converter.convert(jwt().subject("alice").build()))
                .isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    @DisplayName("A roles claim that is not an array is rejected")
    void rejectsRolesThatAreNotAnArray() {
        // when / then
        assertThatThrownBy(
                        () -> converter.convert(jwt().subject(UUID.randomUUID().toString())
                                .claim("roles", "BUYER SELLER")
                                .build()))
                .isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    @DisplayName("An unknown or non-string role is rejected, never skipped")
    void rejectsUnknownRoles() {
        // when / then
        assertThatThrownBy(
                        () -> converter.convert(jwt().subject(UUID.randomUUID().toString())
                                .claim("roles", List.of("BUYER", "ROLE_ADMIN"))
                                .build()))
                .isInstanceOf(InvalidBearerTokenException.class);
        assertThatThrownBy(
                        () -> converter.convert(jwt().subject(UUID.randomUUID().toString())
                                .claim("roles", List.of(1))
                                .build()))
                .isInstanceOf(InvalidBearerTokenException.class);
    }
}
