package com.example.demo.auth.service;

import static com.example.demo.testdata.auth.AuthTestData.changePasswordRequest;
import static com.example.demo.testdata.auth.AuthTestData.jwt;
import static com.example.demo.testdata.auth.AuthTestData.registerRequest;
import static com.example.demo.testdata.common.UniqueTestData.unique;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.LoginRequest;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.user.exception.UserAlreadyExistsException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

class AuthServiceIT extends ServiceIntegrationSupport {

    @Autowired
    AuthService service;

    @Autowired
    JwtDecoder decoder;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void register_shouldCommitEncodedUserAndCartAndIssueVerifiableToken() {
        new UserFixtures(entityManager, transactionManager).role();
        LoginRequest request = registerRequest();
        request.setUsername(unique("registered_"));

        Jwt token = decoder.decode(service.register(request).getAccessToken());

        assertThat(token.getSubject()).isEqualTo(request.getUsername());
        assertThat(token.getClaimAsStringList("roles")).contains("ROLE_USER");
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM carts WHERE user_id=?",
                Integer.class,
                Long.valueOf(token.getClaim("userId").toString())
            )
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject(
                "SELECT password FROM users WHERE username=?",
                String.class,
                request.getUsername()
            )
        ).isNotEqualTo(request.getPassword());
    }

    @Test
    void register_shouldRejectDuplicateUsernameWithoutCreatingAnotherUserOrCart() {
        new UserFixtures(entityManager, transactionManager).role();
        LoginRequest request = registerRequest();
        request.setUsername(unique("duplicate_"));
        service.register(request);

        assertThrows(UserAlreadyExistsException.class, () -> service.register(request));
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE username=?",
                Integer.class,
                request.getUsername()
            )
        ).isEqualTo(1);
    }

    @Test
    void login_shouldIssueTokenForPersistedCredentials() {
        new UserFixtures(entityManager, transactionManager).role();
        LoginRequest request = registerRequest();
        request.setUsername(unique("login_"));
        service.register(request);

        assertThat(decoder.decode(service.login(request).getAccessToken()).getSubject()).isEqualTo(
            request.getUsername()
        );
    }

    @Test
    void login_shouldRejectWrongPassword() {
        new UserFixtures(entityManager, transactionManager).role();
        LoginRequest request = registerRequest();
        request.setUsername(unique("login_"));
        service.register(request);
        request.setPassword("WrongPassword123!");

        assertThrows(BadCredentialsException.class, () -> service.login(request));
    }

    @Test
    void logout_shouldRemoveThreadAuthentication() {
        SecurityContextHolder.getContext().setAuthentication(
            org.springframework.security.authentication.UsernamePasswordAuthenticationToken.unauthenticated(
                "alice",
                "secret"
            )
        );
        service.logout(null);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void changePassword_shouldCommitNewCredentials() {
        new UserFixtures(entityManager, transactionManager).role();
        LoginRequest request = registerRequest();
        request.setUsername(unique("password_"));
        Jwt token = decoder.decode(service.register(request).getAccessToken());
        ChangePasswordRequest change = changePasswordRequest();

        service.changePassword(Long.valueOf(token.getClaim("userId").toString()), change);

        assertThrows(BadCredentialsException.class, () -> service.login(request));

        request.setPassword(change.getNewPassword());

        assertThat(decoder.decode(service.login(request).getAccessToken()).getSubject()).isEqualTo(
            request.getUsername()
        );
    }
}
