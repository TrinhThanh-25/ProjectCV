package com.example.demo.ratelimit.config;

import com.example.demo.ratelimit.filter.PostAuthRateLimitFilter;
import com.example.demo.ratelimit.filter.PreAuthRateLimitFilter;
import com.example.demo.ratelimit.filter.RateLimitResponseWriter;
import com.example.demo.ratelimit.resolver.RateLimitContextResolver;
import com.example.demo.ratelimit.service.RateLimitService;
import com.example.demo.ratelimit.store.CaffeineRateLimitStore;
import com.example.demo.ratelimit.store.RateLimitStore;
import com.github.benmanes.caffeine.cache.Ticker;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitConfig {

    @Bean
    RateLimitStore rateLimitStore(RateLimitProperties properties) {
        return new CaffeineRateLimitStore(properties.maximumWeight(), Ticker.systemTicker());
    }

    @Bean
    Filters rateLimitFilters(
        RateLimitContextResolver contexts,
        RateLimitService service,
        RateLimitResponseWriter responses
    ) {
        return new Filters(
            new PreAuthRateLimitFilter(contexts, service, responses),
            new PostAuthRateLimitFilter(contexts, service, responses)
        );
    }

    public record Filters(PreAuthRateLimitFilter preAuth, PostAuthRateLimitFilter postAuth) {}
}
