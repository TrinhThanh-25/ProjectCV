package com.example.demo.ratelimit;

import static com.example.demo.ratelimit.model.RateLimitStage.POST_AUTH;
import static com.example.demo.ratelimit.model.RateLimitStage.PRE_AUTH;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.demo.ratelimit.config.RateLimitProperties;
import com.example.demo.ratelimit.config.RateLimitProperties.Algorithm;
import com.example.demo.ratelimit.config.RateLimitProperties.EndpointRule;
import com.example.demo.ratelimit.config.RateLimitProperties.Policy;
import com.example.demo.ratelimit.model.RateLimitContext;
import com.example.demo.ratelimit.model.RateLimitRequest;
import com.example.demo.ratelimit.model.RateLimitScope;
import com.example.demo.ratelimit.model.RateLimitStage;
import com.example.demo.ratelimit.policy.SlidingWindowPolicy;
import com.example.demo.ratelimit.policy.TokenBucketPolicy;
import com.example.demo.ratelimit.resolver.RateLimitContextResolver;
import com.example.demo.ratelimit.resolver.RateLimitKeyResolver;
import com.example.demo.ratelimit.resolver.RateLimitPolicyResolver;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class RateLimitResolverTest {

    private final RateLimitKeyResolver keys = new RateLimitKeyResolver();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void contextUsesTrustedAddressConfiguredEndpointAndOnlyPostAuthIdentity() {
        var policies = resolver(List.of(), List.of(
            rule("/items/{id}", "item", POST_AUTH, "ENDPOINT_USER")));
        var contexts = new RateLimitContextResolver(policies);
        var request = new MockHttpServletRequest("GET", "/shop/items/42");
        request.setContextPath("/shop");
        request.setRemoteAddr("192.0.2.4");
        request.addHeader("X-Forwarded-For", "192.0.2.5");

        assertTrue(contexts.resolve(request, POST_AUTH).userId().isEmpty());
        Jwt jwt = Jwt.withTokenValue("jwt").header("alg", "RS256").claim("userId", 42L).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));

        var pre = contexts.resolve(request, PRE_AUTH);
        assertEquals(Optional.of("192.0.2.4"), pre.clientIp());
        assertTrue(pre.userId().isEmpty());
        assertTrue(pre.endpointId().isEmpty());

        var post = contexts.resolve(request, POST_AUTH);
        assertEquals(Optional.of(42L), post.userId());
        assertEquals(Optional.of("item"), post.endpointId());
        assertEquals("GET", post.httpMethod());
        assertTrue(contexts.resolve(new MockHttpServletRequest("POST", "/items/42"), POST_AUTH)
            .endpointId().isEmpty());
    }

    @Test
    void choosesMostSpecificPatternAndUsesDeclarationOrderForTies() {
        var resolver = resolver(List.of("GLOBAL"), List.of(
            rule("/items/**", "all", POST_AUTH, "ENDPOINT_GLOBAL"),
            rule("/items/{id}", "item", POST_AUTH, "ENDPOINT_GLOBAL"),
            rule("/items/{other}", "later", POST_AUTH, "ENDPOINT_GLOBAL"),
            rule("/items/sale", "sale", POST_AUTH, "ENDPOINT_GLOBAL")));
        var contexts = new RateLimitContextResolver(resolver);
        assertEquals(Optional.of("sale"), contexts.resolve(
            new MockHttpServletRequest("GET", "/items/sale"), POST_AUTH).endpointId());
        var first = contexts.resolve(new MockHttpServletRequest("GET", "/items/1"), POST_AUTH);
        var second = contexts.resolve(new MockHttpServletRequest("GET", "/items/2"), POST_AUTH);
        assertEquals(Optional.of("item"), first.endpointId());
        assertEquals(resolver.resolve(first, POST_AUTH), resolver.resolve(second, POST_AUTH));
        var unknown = contexts.resolve(new MockHttpServletRequest("GET", "/elsewhere"), PRE_AUTH);
        assertEquals(List.of("GLOBAL"), ids(resolver.resolve(unknown, PRE_AUTH)));
    }

    @Test
    void selectsDisjointScopesAndSkipsUserPoliciesForAnonymousRequests() {
        var resolver = resolver(List.of("GLOBAL", "IP", "USER", "IP"), List.of(
            rule("/items/{id}", "route", PRE_AUTH, "early-ip"),
            rule("/items/{id}", "route", POST_AUTH, "ENDPOINT_GLOBAL", "ENDPOINT_IP",
                "ENDPOINT_USER", "ENDPOINT_IP")));
        var authenticated = context("192.0.2.4", 1L, "route");
        var anonymous = context("192.0.2.4", null, "route");

        assertEquals(List.of("GLOBAL", "IP", "early-ip"), ids(resolver.resolve(authenticated, PRE_AUTH)));
        assertEquals(List.of("USER", "ENDPOINT_GLOBAL", "ENDPOINT_IP", "ENDPOINT_USER"),
            ids(resolver.resolve(authenticated, POST_AUTH)));
        assertEquals(List.of("ENDPOINT_GLOBAL", "ENDPOINT_IP"), ids(resolver.resolve(anonymous, POST_AUTH)));
    }

    @Test
    void keysShareGlobalQuotaAndIsolateSubjectsAndPolicies() {
        var first = context("2001:db8::1", 1L, "first");
        var second = context("2001:db8::2", 2L, "second");
        for (RateLimitScope scope : RateLimitScope.values()) {
            var policy = definition(scope).toPolicy("a:b");
            var alternate = definition(scope).toPolicy("a");
            String key = keys.resolve(policy, first).orElseThrow();
            assertTrue(key.startsWith("ratelimit:"));
            assertNotEquals(key, keys.resolve(alternate, first).orElseThrow());
            assertEquals(scope == RateLimitScope.GLOBAL, keys.resolve(policy, second).orElseThrow().equals(key));
        }
    }

    @Test
    void rejectsInvalidConfigurationsAtStartup() {
        assertThrows(IllegalArgumentException.class, () -> resolver(List.of("missing"), List.of()));
        assertThrows(IllegalArgumentException.class, () ->
            resolver(List.of(), List.of(rule("/items", "item", PRE_AUTH, "ENDPOINT_USER"))));
        assertThrows(IllegalArgumentException.class, () -> resolver(List.of(), List.of(
            rule("/items", "item", PRE_AUTH, "ENDPOINT_IP"),
            rule("/items", "item", POST_AUTH, "ENDPOINT_IP"))));
        assertThrows(IllegalArgumentException.class, () -> resolver(List.of(), List.of(
            rule("/items", "item", POST_AUTH, "ENDPOINT_IP"),
            rule("/items", "second", POST_AUTH, "ENDPOINT_GLOBAL"))));
        assertThrows(IllegalArgumentException.class, () ->
            resolver(List.of(), List.of(rule("/items/{id", "item", POST_AUTH, "ENDPOINT_IP"))));
        assertThrows(IllegalArgumentException.class, () ->
            new TokenBucketPolicy("invalid", RateLimitScope.IP, 1, 0, Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class, () ->
            new SlidingWindowPolicy("invalid", RateLimitScope.USER, 1, Duration.ZERO));
    }

    @Test
    void disabledConfigurationDoesNotResolvePolicies() {
        var disabled = new RateLimitPolicyResolver(keys, new RateLimitProperties(false, 100,
            Map.of("global", definition(RateLimitScope.GLOBAL)), List.of("global"), List.of(), "/**"));
        assertTrue(disabled.resolve(context(null, null, null), PRE_AUTH).isEmpty());
    }

    private RateLimitPolicyResolver resolver(List<String> general, List<EndpointRule> rules) {
        Map<String, Policy> policies = new HashMap<>(Arrays.stream(RateLimitScope.values())
            .collect(Collectors.toMap(Enum::name, this::definition)));
        policies.put("early-ip", definition(RateLimitScope.ENDPOINT_IP));
        return new RateLimitPolicyResolver(keys, new RateLimitProperties(true, 100, policies, general, rules, "/**"));
    }

    private EndpointRule rule(String pattern, String endpoint, RateLimitStage stage, String... policies) {
        return new EndpointRule("GET", pattern, endpoint, stage, List.of(policies));
    }

    private Policy definition(RateLimitScope scope) {
        return new Policy(scope, Algorithm.SLIDING_WINDOW, 0, 0, null, 2, Duration.ofSeconds(10));
    }

    private RateLimitContext context(String ip, Long user, String endpoint) {
        return new RateLimitContext(Optional.ofNullable(ip), Optional.ofNullable(user),
            Optional.ofNullable(endpoint), "GET");
    }

    private List<String> ids(List<RateLimitRequest> requests) {
        return requests.stream().map(request -> request.policy().id()).toList();
    }
}
