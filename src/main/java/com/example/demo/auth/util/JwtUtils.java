package com.example.demo.auth.util;

import org.springframework.security.oauth2.jwt.Jwt;

public final class JwtUtils {

    private JwtUtils() {}

    public static Long getUserId(Jwt jwt) {
        return Long.valueOf(jwt.getClaim("userId").toString());
    }
}
