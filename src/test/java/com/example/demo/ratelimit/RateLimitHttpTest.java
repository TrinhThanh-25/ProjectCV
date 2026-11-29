package com.example.demo.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.auth.security.CustomJwtAuthenticationConverter;
import com.example.demo.config.ControllerTestSupport;
import com.example.demo.ratelimit.config.RateLimitConfig;
import com.example.demo.ratelimit.filter.PostAuthRateLimitFilter;
import com.example.demo.ratelimit.filter.PreAuthRateLimitFilter;
import com.example.demo.ratelimit.filter.RateLimitResponseWriter;
import com.example.demo.ratelimit.model.RateLimitDecision;
import com.example.demo.ratelimit.model.RateLimitRequest;
import com.example.demo.ratelimit.resolver.RateLimitContextResolver;
import com.example.demo.ratelimit.resolver.RateLimitKeyResolver;
import com.example.demo.ratelimit.resolver.RateLimitPolicyResolver;
import com.example.demo.ratelimit.service.RateLimitService;
import com.example.demo.ratelimit.store.RateLimitStore;
import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.PropertySource;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.filter.CorsFilter;

@WebMvcTest(RateLimitHttpTest.Endpoints.class)
@Import({RateLimitHttpTest.Endpoints.class, RateLimitConfig.class, RateLimitService.class,
    RateLimitContextResolver.class, RateLimitPolicyResolver.class, RateLimitKeyResolver.class,
    RateLimitResponseWriter.class})
@ContextConfiguration(initializers = RateLimitHttpTest.Policies.class)
class RateLimitHttpTest extends ControllerTestSupport {

    @Autowired
    FilterChainProxy security;

    @Autowired
    ApplicationContext context;

    @Autowired
    JwtDecoder decoder;

    @Autowired
    CustomJwtAuthenticationConverter converter;

    @MockitoBean
    RateLimitStore store;

    @BeforeEach
    void arrange() {
        TestSecurityContextHolder.clearContext();
        when(store.consume(any())).thenAnswer(call -> RateLimitDecision.allowed(9));
    }

    @Test
    void filtersAreRegisteredExactlyOnceAndOrderedInTheProductionSecurityChain() {
        List<Filter> chain = security.getFilters("/items/1");
        assertThat(chain).extracting(Object::getClass).containsSubsequence(
            CorsFilter.class, PreAuthRateLimitFilter.class, CsrfFilter.class,
            BearerTokenAuthenticationFilter.class, PostAuthRateLimitFilter.class, AuthorizationFilter.class);
        assertThat(chain).filteredOn(filter -> filter instanceof PreAuthRateLimitFilter).hasSize(1);
        assertThat(chain).filteredOn(filter -> filter instanceof PostAuthRateLimitFilter).hasSize(1);
        assertThat(context.getBeansOfType(PreAuthRateLimitFilter.class)).isEmpty();
        assertThat(context.getBeansOfType(PostAuthRateLimitFilter.class)).isEmpty();
    }

    @Test
    void authenticatesCookieBetweenStagesAndChargesEachPolicyOnce() throws Exception {
        Jwt jwt = Jwt.withTokenValue("valid").header("alg", "RS256").claim("userId", 42L).build();
        when(decoder.decode("valid")).thenReturn(jwt);
        when(converter.convert(jwt)).thenReturn(new JwtAuthenticationToken(jwt, List.of()));

        mvc.perform(get("/items/1").cookie(new Cookie("access_token", "valid")))
            .andExpect(status().isOk()).andExpect(content().string("item"));

        var order = inOrder(store, decoder, converter);
        order.verify(store).consume(argThat(this::isGlobal));
        order.verify(store).consume(argThat(this::isIp));
        order.verify(decoder).decode("valid");
        order.verify(converter).convert(jwt);
        order.verify(store).consume(argThat(request -> matches(request, "user") && request.key().endsWith("2:42")));
        order.verify(store).consume(argThat(request -> matches(request, "item-global")));
        order.verify(store).consume(argThat(request -> matches(request, "item-user") && request.key().endsWith("2:42")));
        order.verify(store).consume(argThat(request -> matches(request, "item-ip")));
        verifyNoMoreInteractions(store, decoder, converter);
    }

    @Test
    void malformedCookieStillConsumesEarlyQuotasAndKeepsAuthenticationError() throws Exception {
        when(decoder.decode("bad")).thenThrow(new BadJwtException("bad cookie"));
        mvc.perform(get("/items/1").cookie(new Cookie("access_token", "bad")))
            .andExpect(status().isUnauthorized());

        var order = inOrder(store, decoder);
        order.verify(store).consume(argThat(this::isGlobal));
        order.verify(store).consume(argThat(this::isIp));
        order.verify(decoder).decode("bad");
        order.verifyNoMoreInteractions();
    }

    @Test
    void loginIpRejectsBeforeCsrfAndWithoutJwt() throws Exception {
        reject("login-ip");
        mvc.perform(post("/api/auth/login"))
            .andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "2"))
            .andExpect(jsonPath("$.status").value(429));
        verifyNoInteractions(decoder);
    }

    @Test
    void earlyIpRejectionSkipsDecoderAndController() throws Exception {
        reject("ip");
        mvc.perform(get("/items/1").cookie(new Cookie("access_token", "bad")))
            .andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "2"));
        verifyNoInteractions(decoder);
    }

    @Test
    void earlyGlobalRejectionStopsBeforeAnyOtherPolicy() throws Exception {
        reject("global");
        mvc.perform(get("/api/csrf")).andExpect(status().isTooManyRequests());
        var order = inOrder(store);
        order.verify(store).consume(argThat(this::isGlobal));
        order.verifyNoMoreInteractions();
    }

    @Test
    void anonymousLoginKeepsCsrfAndSkipsUserPolicy() throws Exception {
        mvc.perform(post("/api/auth/login").with(csrf())).andExpect(status().isOk())
            .andExpect(content().string("login"));
        var order = inOrder(store);
        order.verify(store).consume(argThat(this::isGlobal));
        order.verify(store).consume(argThat(this::isIp));
        order.verify(store).consume(argThat(request -> matches(request, "login-ip")));
        order.verifyNoMoreInteractions();
        verifyNoInteractions(decoder);
    }

    @Test
    void anonymousRequestReachesPostAuthEndpointQuotaBeforeAuthorization() throws Exception {
        mvc.perform(get("/items/1")).andExpect(status().isUnauthorized());
        var order = inOrder(store);
        order.verify(store).consume(argThat(this::isGlobal));
        order.verify(store).consume(argThat(this::isIp));
        order.verify(store).consume(argThat(request -> matches(request, "item-global")));
        order.verify(store).consume(argThat(request -> matches(request, "item-ip")));
        order.verifyNoMoreInteractions();
    }

    @ParameterizedTest
    @ValueSource(strings = {"user", "item-global", "item-user", "item-ip"})
    void postAuthRejectionSkipsControllerAndUsesSharedErrorWriter(String policyId) throws Exception {
        Jwt jwt = Jwt.withTokenValue("valid").header("alg", "RS256").claim("userId", 42L).build();
        when(decoder.decode("valid")).thenReturn(jwt);
        when(converter.convert(jwt)).thenReturn(new JwtAuthenticationToken(jwt, List.of()));
        reject(policyId);
        mvc.perform(get("/items/2").cookie(new Cookie("access_token", "valid")))
            .andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "2"))
            .andExpect(jsonPath("$.path").value("/items/2"));
    }

    @Test
    void storeFailureReturns503WithoutRetryAfterOrBackendDetails() throws Exception {
        doThrow(new IllegalStateException("backend details")).when(store).consume(any());
        mvc.perform(get("/api/csrf")).andExpect(status().isServiceUnavailable())
            .andExpect(header().doesNotExist("Retry-After"))
            .andExpect(jsonPath("$.message").value("Request rate limiting is unavailable"));
    }

    private void reject(String id) {
        when(store.consume(argThat(request -> matches(request, id))))
            .thenReturn(RateLimitDecision.rejected(id, Duration.ofMillis(1500)));
    }

    private boolean matches(RateLimitRequest request, String id) {
        return request != null && id.equals(request.policy().id());
    }

    private boolean isGlobal(RateLimitRequest request) {
        return matches(request, "global");
    }

    private boolean isIp(RateLimitRequest request) {
        return matches(request, "ip");
    }

    @RestController
    static class Endpoints {

        @GetMapping("/items/{id}")
        String item() {
            return "item";
        }

        @PostMapping("/api/auth/login")
        String login() {
            return "login";
        }
    }

    static class Policies implements ApplicationContextInitializer<ConfigurableApplicationContext> {

        @Override
        public void initialize(ConfigurableApplicationContext application) {
            // This fixture owns its entire rule list. Test the shipped YAML in InitialRateLimitConfigTest.
            var sources = application.getEnvironment().getPropertySources();
            var defaultSources = sources.stream()
                .map(PropertySource::getName)
                .filter(name -> name.contains("rate-limits.yml"))
                .toList();
            defaultSources.forEach(sources::remove);
            var scopes = Map.of(
                "global", "GLOBAL", "ip", "IP", "user", "USER", "login-ip", "ENDPOINT_IP",
                "item-global", "ENDPOINT_GLOBAL", "item-user", "ENDPOINT_USER", "item-ip", "ENDPOINT_IP");
            scopes.forEach((id, scope) -> {
                String prefix = "app.rate-limit.policies." + id;
                TestPropertySourceUtils.addInlinedPropertiesToEnvironment(application,
                    prefix + ".scope=" + scope, prefix + ".algorithm=SLIDING_WINDOW",
                    prefix + ".max-requests=10", prefix + ".window=5s");
            });
            TestPropertySourceUtils.addInlinedPropertiesToEnvironment(application,
                "app.rate-limit.enabled=true",
                "app.rate-limit.included-path=/**",
                "app.rate-limit.general=global,ip,user",
                "app.rate-limit.endpoint-rules[0].method=POST",
                "app.rate-limit.endpoint-rules[0].pattern=/api/auth/login",
                "app.rate-limit.endpoint-rules[0].endpoint-id=login",
                "app.rate-limit.endpoint-rules[0].stage=PRE_AUTH",
                "app.rate-limit.endpoint-rules[0].policies=login-ip",
                "app.rate-limit.endpoint-rules[1].method=GET",
                "app.rate-limit.endpoint-rules[1].pattern=/items/{id}",
                "app.rate-limit.endpoint-rules[1].endpoint-id=item",
                "app.rate-limit.endpoint-rules[1].stage=POST_AUTH",
                "app.rate-limit.endpoint-rules[1].policies=item-global,item-user,item-ip");
        }
    }
}
