package com.example.demo.ratelimit.filter;

import com.example.demo.ratelimit.model.RateLimitDecision;
import com.example.demo.ratelimit.model.RateLimitStage;
import com.example.demo.ratelimit.resolver.RateLimitContextResolver;
import com.example.demo.ratelimit.service.RateLimitService;
import com.example.demo.ratelimit.store.RateLimitStoreUnavailableException;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

abstract class RateLimitSecurityFilter extends OncePerRequestFilter {

    private final RateLimitStage stage;
    private final RateLimitContextResolver contexts;
    private final RateLimitService service;
    private final RateLimitResponseWriter responses;

    RateLimitSecurityFilter(
        RateLimitStage stage,
        RateLimitContextResolver contexts,
        RateLimitService service,
        RateLimitResponseWriter responses
    ) {
        this.stage = stage;
        this.contexts = contexts;
        this.service = service;
        this.responses = responses;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getDispatcherType() != DispatcherType.REQUEST || !contexts.appliesTo(request);
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request, HttpServletResponse response, FilterChain chain
    ) throws ServletException, IOException {
        RateLimitDecision decision;
        try {
            decision = service.evaluate(contexts.resolve(request, stage), stage);
        } catch (RateLimitStoreUnavailableException exception) {
            responses.unavailable(request, response);
            return;
        }
        if (decision.allowed()) {
            chain.doFilter(request, response);
        } else {
            responses.reject(request, response, decision);
        }
    }
}
