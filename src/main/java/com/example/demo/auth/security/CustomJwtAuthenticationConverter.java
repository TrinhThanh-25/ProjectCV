package com.example.demo.auth.security;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class CustomJwtAuthenticationConverter
    implements Converter<Jwt, AbstractAuthenticationToken>
{

    private final UserService userService;
    private final AccountStatusUserDetailsChecker accountStatusChecker;

    @Override
    @Transactional(readOnly = true)
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long userId;
        try {
            userId = Long.valueOf(jwt.getClaim("userId").toString());
            if (userId <= 0) {
                throw new IllegalArgumentException("Invalid user ID");
            }
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new InvalidBearerTokenException("Invalid user ID in access token", exception);
        }

        User user;
        try {
            user = userService.getUserEntity(userId);
        } catch (ResourceNotFoundException exception) {
            throw new InvalidBearerTokenException("Access token user no longer exists", exception);
        }

        CustomUserDetails userDetails = new CustomUserDetails(user);
        accountStatusChecker.check(userDetails);
        return new JwtAuthenticationToken(
            jwt,
            userDetails.getAuthorities(),
            userDetails.getUsername()
        );
    }
}
