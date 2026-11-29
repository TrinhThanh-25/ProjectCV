package com.example.demo.ratelimit.resolver;

import com.example.demo.auth.oauth2.user.CustomOidcUser;
import com.example.demo.auth.util.JwtUtils;
import com.example.demo.ratelimit.model.RateLimitContext;
import com.example.demo.ratelimit.model.RateLimitStage;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class RateLimitContextResolver {

    private final RateLimitPolicyResolver policies;

    public RateLimitContextResolver(RateLimitPolicyResolver policies) {
        this.policies = policies;
    }

    public boolean appliesTo(HttpServletRequest request) {
        return policies.appliesTo(request);
    }

    public RateLimitContext resolve(HttpServletRequest request, RateLimitStage stage) {
        Optional<String> ip = Optional.ofNullable(request.getRemoteAddr()).filter(address -> !address.isBlank());
        Optional<Long> user = stage == RateLimitStage.POST_AUTH ? userId() : Optional.empty();
        return new RateLimitContext(ip, user, policies.matchEndpoint(request, stage), request.getMethod());
    }

    private Optional<Long> userId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }

        return switch (authentication.getPrincipal()) {
            case Jwt jwt -> Optional.of(JwtUtils.getUserId(jwt));
            case CustomOidcUser oidcUser -> Optional.ofNullable(oidcUser.getUser().getId());
            case null, default -> Optional.empty();
        };
    }
}
