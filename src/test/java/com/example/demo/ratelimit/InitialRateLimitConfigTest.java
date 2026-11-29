package com.example.demo.ratelimit;

import static com.example.demo.ratelimit.model.RateLimitStage.POST_AUTH;
import static com.example.demo.ratelimit.model.RateLimitStage.PRE_AUTH;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.ratelimit.config.RateLimitProperties;
import com.example.demo.ratelimit.model.RateLimitRequest;
import com.example.demo.ratelimit.model.RateLimitStage;
import com.example.demo.ratelimit.policy.SlidingWindowPolicy;
import com.example.demo.ratelimit.policy.TokenBucketPolicy;
import com.example.demo.ratelimit.resolver.RateLimitContextResolver;
import com.example.demo.ratelimit.resolver.RateLimitKeyResolver;
import com.example.demo.ratelimit.resolver.RateLimitPolicyResolver;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

class InitialRateLimitConfigTest {

    private final RateLimitProperties properties = loadProperties();
    private final RateLimitPolicyResolver policies = new RateLimitPolicyResolver(new RateLimitKeyResolver(), properties);
    private final RateLimitContextResolver contexts = new RateLimitContextResolver(policies);

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void importsAllPoliciesAndMapsOnlyExistingControllerMethods() throws ClassNotFoundException {
        var actual = controllerMappings();
        assertThat(properties.enabled()).isTrue();
        assertThat(properties.policies()).hasSize(23);
        assertThat(properties.endpointRules()).hasSize(28).allSatisfy(rule ->
            assertThat(actual).contains(rule.method() + " " + rule.pattern()));
    }

    @Test
    void appliesGeneralAndLoginPoliciesOnlyAtTheConfiguredStages() {
        var login = request("POST", "/api/auth/login");
        assertThat(contexts.appliesTo(login)).isTrue();
        assertThat(contexts.appliesTo(request("GET", "/oauth2/authorization/google"))).isFalse();
        assertThat(ids(resolve(login, PRE_AUTH))).containsExactly("api-global", "api-ip", "login-ip");
        assertThat(resolve(login, POST_AUTH)).isEmpty();

        var global = (TokenBucketPolicy) properties.policies().get("api-global").toPolicy("api-global");
        assertThat(global.capacity()).isEqualTo(60);
        assertThat(global.refillTokens()).isEqualTo(20);
        assertThat(global.refillPeriod()).isEqualTo(Duration.ofSeconds(1));
        var loginPolicy = (SlidingWindowPolicy) properties.policies().get("login-ip").toPolicy("login-ip");
        assertThat(loginPolicy.maxRequests()).isEqualTo(5);
        assertThat(loginPolicy.window()).isEqualTo(Duration.ofMinutes(1));
    }

    @Test
    void checkoutAndPaymentApplyBothPoliciesOnlyAfterAuthentication() {
        var checkout = request("POST", "/api/me/cart/checkout");
        var payment = request("POST", "/api/me/orders/10/pay");
        assertThat(ids(resolve(checkout, PRE_AUTH))).containsExactly("api-global", "api-ip");
        authenticate();

        assertThat(ids(resolve(checkout, POST_AUTH))).containsExactly("api-user", "checkout-user", "checkout-global");
        assertThat(ids(resolve(payment, POST_AUTH))).containsExactly("api-user", "payment-user", "payment-global");
        assertThat(ids(resolve(request("GET", "/api/me/orders/10"), POST_AUTH)))
            .containsExactly("api-user", "order-detail-user");
        assertThat(ids(resolve(request("GET", "/api/me"), POST_AUTH))).containsExactly("api-user");
    }

    @Test
    void groupsProductReadsAndCartWritesWithoutUsingPathVariablesInKeys() {
        var productList = resolve(request("GET", "/api/products"), PRE_AUTH);
        assertThat(ids(productList)).containsExactly("api-global", "api-ip", "product-list-ip");
        assertThat(resolve(request("GET", "/api/shops/22/products"), PRE_AUTH)).isEqualTo(productList);
        assertThat(ids(resolve(request("GET", "/api/products/123/reviews"), PRE_AUTH)))
            .containsExactly("api-global", "api-ip", "product-reviews-ip");
        authenticate();

        var cart = resolve(request("POST", "/api/me/cart/items"), POST_AUTH);
        assertThat(ids(cart)).containsExactly("api-user", "cart-item-user");
        assertThat(resolve(request("DELETE", "/api/me/cart/items/99"), POST_AUTH)).isEqualTo(cart);
        assertThat(resolve(request("PUT", "/api/me/cart/items/99/quantity"), POST_AUTH)).isEqualTo(cart);
        assertThat(resolve(request("POST", "/api/me/cart/items/99/change-variant"), POST_AUTH)).isEqualTo(cart);
        assertThat(resolve(request("PUT", "/api/me/cart/items/12/selection"), POST_AUTH)).isEqualTo(cart);
    }

    private static RateLimitProperties loadProperties() {
        var environment = new MockEnvironment();
        ConfigDataEnvironmentPostProcessor.applyTo(environment);
        return Binder.get(environment).bind("app.rate-limit", RateLimitProperties.class).get();
    }

    private Set<String> controllerMappings() throws ClassNotFoundException {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        Set<String> mappings = new HashSet<>();
        for (var candidate : scanner.findCandidateComponents("com.example.demo")) {
            Class<?> controller = Class.forName(candidate.getBeanClassName());
            var base = AnnotatedElementUtils.findMergedAnnotation(controller, RequestMapping.class);
            if (base == null) {
                continue;
            }
            for (var method : controller.getDeclaredMethods()) {
                var route = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (route == null) {
                    continue;
                }
                String[] paths = route.path().length == 0 ? new String[] {""} : route.path();
                for (var verb : route.method()) {
                    for (String prefix : base.path()) {
                        for (String suffix : paths) {
                            mappings.add(verb + " " + prefix + suffix);
                        }
                    }
                }
            }
        }
        return mappings;
    }

    private List<RateLimitRequest> resolve(MockHttpServletRequest request, RateLimitStage stage) {
        return policies.resolve(contexts.resolve(request, stage), stage);
    }

    private List<String> ids(List<RateLimitRequest> requests) {
        return requests.stream().map(request -> request.policy().id()).toList();
    }

    private MockHttpServletRequest request(String method, String path) {
        var request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr("192.0.2.5");
        return request;
    }

    private void authenticate() {
        var jwt = Jwt.withTokenValue("verified").header("alg", "RS256").claim("userId", 42L).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    }
}
