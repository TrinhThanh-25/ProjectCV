package com.example.demo.config;

import com.example.demo.auth.config.CorsConfig;
import com.example.demo.auth.config.SecurityConfig;
import com.example.demo.auth.oauth2.OAuth2LoginFailureHandler;
import com.example.demo.auth.oauth2.OAuth2LoginSuccessHandler;
import com.example.demo.auth.oauth2.service.CustomOidcUserService;
import com.example.demo.auth.security.CookieBearerTokenResolver;
import com.example.demo.auth.security.CustomJwtAuthenticationConverter;
import com.example.demo.auth.security.RestAccessDeniedHandler;
import com.example.demo.auth.security.RestAuthenticationEntryPoint;
import com.example.demo.auth.service.CustomUserDetailsService;
import com.example.demo.user.enums.PermissionName;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

/** Shared MVC slice infrastructure; production filters and method security remain enabled. */
@ActiveProfiles("test")
@Import({
    SecurityConfig.class,
    CorsConfig.class,
    CookieBearerTokenResolver.class,
    RestAuthenticationEntryPoint.class,
    RestAccessDeniedHandler.class,
})
@MockitoBean(
    types = {
        CustomUserDetailsService.class,
        CustomOidcUserService.class,
        OAuth2LoginSuccessHandler.class,
        OAuth2LoginFailureHandler.class,
        CustomJwtAuthenticationConverter.class,
        JwtDecoder.class,
    }
)
public abstract class ControllerTestSupport {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @BeforeEach
    void authenticateUser() {
        // HTTP business tests retain the filters without sharing rate-limit quotas.
        Jwt jwt = Jwt.withTokenValue("test-token")
            .header("alg", "HS256")
            .claim("userId", 1L)
            .subject("alice")
            .build();
        // Authentication is test input; decoding and social login are outside the MVC contract.
        List<SimpleGrantedAuthority> authorities = Arrays.stream(PermissionName.values())
            .map(permission -> new SimpleGrantedAuthority(permission.name()))
            .toList();
        TestSecurityContextHolder.setAuthentication(new JwtAuthenticationToken(jwt, authorities));
    }

    @AfterEach
    void clearAuthentication() {
        TestSecurityContextHolder.clearContext();
    }
}
