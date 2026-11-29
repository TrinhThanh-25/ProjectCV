package com.example.demo.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.auth.security.CustomUserDetails;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

class JwtServiceIT extends ServiceIntegrationSupport {

    @Autowired
    JwtTokenService service;

    @Autowired
    JwtDecoder decoder;

    @Autowired
    UserService users;

    @Test
    void generateAccessToken_shouldSignTokenWithPersistedIdentityAndConfiguredExpiration() {
        Long userId = new UserFixtures(entityManager, transactionManager).user();
        String username = jdbc.queryForObject(
            "SELECT username FROM users WHERE id=?",
            String.class,
            userId
        );
        User user = users.getUserEntity(username);
        CustomUserDetails details = new CustomUserDetails(user);
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
            details,
            null,
            details.getAuthorities()
        );

        Jwt token = decoder.decode(service.generateAccessToken(authentication));

        assertThat(token.getClaim("userId").toString()).isEqualTo(userId.toString());
        assertThat(token.getSubject()).isEqualTo(username);
        assertThat(token.getClaimAsStringList("roles")).containsExactly("ROLE_USER");
        assertThat(token.getClaimAsStringList("permissions")).contains("PROFILE_MANAGE");
        assertThat(token.getExpiresAt()).isEqualTo(
            token.getIssuedAt().plusSeconds(service.getAccessTokenExpirationSeconds())
        );
    }

    @Test
    void generateAccessToken_shouldProduceTokenRejectedAfterSignatureTampering() {
        Long userId = new UserFixtures(entityManager, transactionManager).user();
        String username = jdbc.queryForObject(
            "SELECT username FROM users WHERE id=?",
            String.class,
            userId
        );
        String token = service.generateAccessToken(
            UsernamePasswordAuthenticationToken.authenticated(username, null, List.of())
        );
        int signatureStart = token.lastIndexOf('.') + 1;
        String tampered =
            token.substring(0, signatureStart) +
            (token.charAt(signatureStart) == 'A' ? 'B' : 'A') +
            token.substring(signatureStart + 1);

        assertThrows(JwtException.class, () -> decoder.decode(tampered));
    }

    @Test
    void getAccessTokenExpirationSeconds_shouldReadTestProfileLifetime() {
        assertThat(service.getAccessTokenExpirationSeconds()).isEqualTo(900);
    }
}
