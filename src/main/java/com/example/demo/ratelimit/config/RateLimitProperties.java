package com.example.demo.ratelimit.config;

import com.example.demo.ratelimit.model.RateLimitScope;
import com.example.demo.ratelimit.model.RateLimitStage;
import com.example.demo.ratelimit.policy.RateLimitPolicy;
import com.example.demo.ratelimit.policy.SlidingWindowPolicy;
import com.example.demo.ratelimit.policy.TokenBucketPolicy;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.rate-limit", ignoreUnknownFields = false)
public record RateLimitProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue("100000") int maximumWeight,
    Map<String, Policy> policies,
    List<String> general,
    List<EndpointRule> endpointRules,
    @DefaultValue("/**") String includedPath
) {
    public RateLimitProperties {
        if (maximumWeight < 2) {
            throw new IllegalArgumentException("Rate-limit maximum weight must be at least 2");
        }
        policies = policies == null ? Map.of() : Map.copyOf(policies);
        general = general == null ? List.of() : List.copyOf(general);
        endpointRules = endpointRules == null ? List.of() : List.copyOf(endpointRules);
        if (includedPath == null || !includedPath.startsWith("/")) {
            throw new IllegalArgumentException("Rate-limit included path must start with /");
        }
    }

    public record EndpointRule(
        String method,
        String pattern,
        String endpointId,
        RateLimitStage stage,
        List<String> policies
    ) {
        public EndpointRule {
            if (method == null || !method.matches("[A-Z][A-Z0-9_-]*")
                || pattern == null || !pattern.startsWith("/")
                || endpointId == null || endpointId.isBlank() || stage == null
                || policies == null || policies.isEmpty()) {
                throw new IllegalArgumentException("Invalid rate-limit endpoint rule: " + method + " " + pattern);
            }
            policies = List.copyOf(policies);
        }
    }

    public enum Algorithm {
        TOKEN_BUCKET,
        SLIDING_WINDOW
    }

    public record Policy(
        RateLimitScope scope,
        Algorithm algorithm,
        long capacity,
        long refillTokens,
        Duration refillPeriod,
        int maxRequests,
        Duration window
    ) {
        public RateLimitPolicy toPolicy(String id) {
            if (algorithm == null) {
                throw new IllegalArgumentException("Missing algorithm for rate-limit policy " + id);
            }
            return switch (algorithm) {
                case TOKEN_BUCKET -> new TokenBucketPolicy(id, scope, capacity, refillTokens, refillPeriod);
                case SLIDING_WINDOW -> new SlidingWindowPolicy(id, scope, maxRequests, window);
            };
        }
    }
}
