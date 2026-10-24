package com.example.demo.auth.service;

import static com.example.demo.testdata.auth.AuthTestData.changePasswordRequest;
import static com.example.demo.testdata.auth.AuthTestData.loginRequest;
import static com.example.demo.testdata.auth.AuthTestData.registerRequest;
import static com.example.demo.testdata.user.UserTestData.activeUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.LoginRequest;
import com.example.demo.cart.service.CartService;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    AuthenticationManager authenticationManager;

    @Mock
    JwtService jwtService;

    @Mock
    UserService userService;

    @Mock
    CartService cartService;

    @InjectMocks
    AuthServiceImpl service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void register_shouldCreateUserAndCartAndReturnAccessToken() {
        LoginRequest request = registerRequest();
        User user = activeUser();
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
            "alice",
            null,
            List.of()
        );
        when(userService.getRegisteredUserEntity("alice", "Password123!")).thenReturn(user);
        when(authenticationManager.authenticate(any())).thenReturn(authentication);
        when(jwtService.generateAccessToken(authentication)).thenReturn("signed-token");

        assertThat(service.register(request)).isEqualTo("signed-token");

        verify(cartService).createCartForUser(user);
    }

    @Test
    void login_shouldAuthenticateRequestCredentialsAndReturnAccessToken() {
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
            "alice",
            null,
            List.of()
        );
        when(authenticationManager.authenticate(any())).thenReturn(authentication);
        when(jwtService.generateAccessToken(authentication)).thenReturn("signed-token");

        assertThat(service.login(loginRequest())).isEqualTo("signed-token");

        ArgumentCaptor<Authentication> captor = ArgumentCaptor.forClass(Authentication.class);

        verify(authenticationManager).authenticate(captor.capture());

        assertThat(captor.getValue().getName()).isEqualTo("alice");
        assertThat(captor.getValue().getCredentials()).isEqualTo("Password123!");
        assertThat(captor.getValue().isAuthenticated()).isFalse();

        verifyNoInteractions(userService, cartService);
    }

    @Test
    void login_shouldNotIssueToken_whenAuthenticationFails() {
        when(authenticationManager.authenticate(any())).thenThrow(
            new BadCredentialsException("Invalid credentials")
        );

        assertThrows(BadCredentialsException.class, () -> service.login(loginRequest()));

        verifyNoInteractions(jwtService);
    }

    @Test
    void logout_shouldClearSecurityContext() {
        SecurityContextHolder.getContext().setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated("alice", null, List.of())
        );

        service.logout();

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void changePassword_shouldUseAuthenticatedUserAndRequestPasswords() {
        ChangePasswordRequest request = changePasswordRequest();

        service.changePassword(1L, request);

        verify(userService).changePassword(1L, "Password123!", "NewPassword123!");
        verifyNoInteractions(jwtService, cartService, authenticationManager);
    }
}
