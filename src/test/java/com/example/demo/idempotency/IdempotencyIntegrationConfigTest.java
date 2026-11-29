package com.example.demo.idempotency;

import static org.assertj.core.api.Assertions.*;
import com.example.demo.auth.config.CorsConfig;
import com.example.demo.ratelimit.config.RateLimitProperties;
import com.example.demo.ratelimit.model.RateLimitStage;
import com.example.demo.ratelimit.resolver.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;

class IdempotencyIntegrationConfigTest {
    @Test void splitRoutesPreserveTheSameCartRateLimitBudgetAndRemoveMixedPutMapping() {
        var env=new MockEnvironment();ConfigDataEnvironmentPostProcessor.applyTo(env);
        var props=Binder.get(env).bind("app.rate-limit",RateLimitProperties.class).get();
        var policies=new RateLimitPolicyResolver(new RateLimitKeyResolver(),props);
        assertThat(policies.matchEndpoint(new MockHttpServletRequest("PUT","/api/me/cart/items/7/quantity"),RateLimitStage.POST_AUTH)).contains("cart-item");
        assertThat(policies.matchEndpoint(new MockHttpServletRequest("POST","/api/me/cart/items/7/change-variant"),RateLimitStage.POST_AUTH)).contains("cart-item");
        assertThat(policies.matchEndpoint(new MockHttpServletRequest("PUT","/api/me/cart/items/7"),RateLimitStage.POST_AUTH)).isEmpty();
    }
    @Test void browserClientsCanSendTheKeyAndReadCreationLocationWithoutCredentialExposure() {
        var request=new MockHttpServletRequest("OPTIONS","/api/me/addresses");
        var config=new CorsConfig().corsConfigurationSource(List.of("https://frontend.example.test")).getCorsConfiguration(request);
        assertThat(config.checkHeaders(List.of("Idempotency-Key","X-XSRF-TOKEN"))).contains("Idempotency-Key");
        assertThat(config.getExposedHeaders()).contains("Location","Retry-After").doesNotContain("Set-Cookie","Authorization");
    }
}
