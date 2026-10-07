package com.example.demo.auth.security;

import java.util.List;
import java.util.stream.Stream;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class CustomJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        List<String> permissions = jwt.getClaimAsStringList("permissions");

        if (roles == null && permissions == null) {
            return new JwtAuthenticationToken(jwt, List.of(), jwt.getSubject());
        }

        List<GrantedAuthority> authorities = roles == null ? List.of() : roles.stream()
                .map(SimpleGrantedAuthority::new)
                .map(GrantedAuthority.class::cast)
                .toList();

        if (permissions != null) {
            authorities = Stream.concat(authorities.stream(), permissions.stream()
                    .map(SimpleGrantedAuthority::new)
                    .map(GrantedAuthority.class::cast))
                    .toList();
        }

        return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
    }
}
