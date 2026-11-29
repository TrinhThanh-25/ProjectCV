package com.example.demo.ratelimit.filter;

import com.example.demo.ratelimit.model.RateLimitStage;
import com.example.demo.ratelimit.resolver.RateLimitContextResolver;
import com.example.demo.ratelimit.service.RateLimitService;

public final class PostAuthRateLimitFilter extends RateLimitSecurityFilter {

    public PostAuthRateLimitFilter(
        RateLimitContextResolver contexts,
        RateLimitService service,
        RateLimitResponseWriter responses
    ) {
        super(RateLimitStage.POST_AUTH, contexts, service, responses);
    }
}
