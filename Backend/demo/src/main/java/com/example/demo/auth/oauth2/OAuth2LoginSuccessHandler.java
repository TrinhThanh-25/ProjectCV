package com.example.demo.auth.oauth2;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import com.example.demo.auth.oauth2.user.CustomOAuth2User;
import com.example.demo.auth.oauth2.user.CustomOidcUser;
import com.example.demo.auth.security.CustomUserDetails;
import com.example.demo.auth.security.JwtCookieService;
import com.example.demo.auth.service.JwtService;
import com.example.demo.user.entity.User;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {
    private final JwtService jwtService;
    private final JwtCookieService jwtCookieService;
    private final OAuth2LoginFailureHandler failureHandler;
    private final String frontendUrl;

    public OAuth2LoginSuccessHandler(
            JwtService jwtService,
            JwtCookieService jwtCookieService,
            OAuth2LoginFailureHandler failureHandler,
            @Value("${frontend.url}") String frontendUrl) {
        this.jwtService = jwtService;
        this.jwtCookieService = jwtCookieService;
        this.failureHandler = failureHandler;
        this.frontendUrl = frontendUrl;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {
        String accessToken;
        try {
            if (!(authentication instanceof OAuth2AuthenticationToken oauth2Token)
                    || !authentication.isAuthenticated()) {
                throw new BadCredentialsException("Invalid social authentication");
            }

            User user = switch (oauth2Token.getAuthorizedClientRegistrationId()) {
                case "google" -> {
                    if (!(oauth2Token.getPrincipal() instanceof CustomOidcUser oidcUser)) {
                        throw new BadCredentialsException("Invalid Google principal");
                    }
                    yield oidcUser.getUser();
                }
                case "facebook" -> {
                    if (!(oauth2Token.getPrincipal() instanceof CustomOAuth2User oauth2User)) {
                        throw new BadCredentialsException("Invalid Facebook principal");
                    }
                    yield oauth2User.getUser();
                }
                default -> throw new BadCredentialsException("Unsupported social provider");
            };
            CustomUserDetails userDetails = new CustomUserDetails(user);
            if (!userDetails.isAccountNonLocked()) {
                throw new LockedException("Account is locked");
            }
            if (!userDetails.isEnabled()) {
                throw new DisabledException("Account is disabled");
            }
            if (user.getUsername() == null || user.getUsername().isBlank()) {
                throw new BadCredentialsException("Missing local username");
            }

            Authentication localAuthentication = UsernamePasswordAuthenticationToken.authenticated(
                    userDetails, null, userDetails.getAuthorities());
            accessToken = jwtService.generateAccessToken(localAuthentication);
        } catch (AuthenticationException exception) {
            failureHandler.onAuthenticationFailure(request, response, exception);
            return;
        }

        // Subsequent API requests authenticate with the issued JWT.
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        jwtCookieService.writeAccessToken(response, accessToken);
        String location = UriComponentsBuilder.fromUriString(frontendUrl)
                .replaceQueryParam("error")
                .replaceQueryParam("login", "success")
                .build().toUriString();
        response.sendRedirect(location);
    }
}
