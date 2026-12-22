package com.trinhthanh.marketplace.platform.internal.idempotency;

import com.trinhthanh.marketplace.platform.api.IdempotencyApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.platform.exception.PlatformErrorCode;
import com.trinhthanh.marketplace.platform.internal.error.ProblemResponseWriter;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.idempotency.Idempotent;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ContentCachingResponseWrapper;

/**
 * For a request to an {@link Idempotent} endpoint that carries {@code Idempotency-Key}: runs the rest of the chain
 * inside one transaction with the key row, and stores the status and body it answered. It runs after authentication,
 * so the key is scoped by the caller and the operation (method and path). A 2xx is kept and replayed; anything else
 * rolls the transaction back with its key row, except the refusals an endpoint asks to keep ({@link Idempotent#refusals}).
 */
@Component
final class IdempotentExecutionFilter extends OncePerRequestFilter {

    /** What a client saw. {@code body} is UTF-8 text: only JSON endpoints are idempotent. */
    record Answer(
            int status,
            @Nullable String contentType,
            @Nullable String location,
            String body) {}

    private final RequestMappingHandlerMapping handlers;
    private final IdempotencyApi idempotency;
    private final TransactionTemplate tx;
    private final ProblemResponseWriter writer;

    IdempotentExecutionFilter(
            RequestMappingHandlerMapping requestMappingHandlerMapping,
            IdempotencyApi idempotency,
            TransactionTemplate tx,
            ProblemResponseWriter writer) {
        this.handlers = requestMappingHandlerMapping;
        this.idempotency = idempotency;
        this.tx = tx;
        this.writer = writer;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(IdempotencyBodyFilter.HEADER);
        UUID caller = caller();
        Idempotent marker = header == null || caller == null ? null : markerOf(request);
        if (marker == null) {
            chain.doFilter(request, response);
            return;
        }
        if (request.getAttribute(IdempotencyBodyFilter.INVALID_ATTRIBUTE) != null) {
            writer.write(
                    request,
                    response,
                    PlatformErrorCode.VALIDATION_FAILED,
                    IdempotencyBodyFilter.INVALID_DETAIL,
                    IdempotencyBodyFilter.INVALID_VIOLATIONS);
            return;
        }
        Object key = request.getAttribute(IdempotencyBodyFilter.KEY_ATTRIBUTE);
        Object hash = request.getAttribute(IdempotencyBodyFilter.HASH_ATTRIBUTE);
        if (!(key instanceof UUID uuid) || !(hash instanceof String requestHash)) {
            throw new IllegalStateException("IdempotencyBodyFilter is not in the filter chain");
        }
        ContentCachingResponseWrapper capture = new ContentCachingResponseWrapper(response);
        Answer answer;
        try {
            answer = Objects.requireNonNull(tx.execute(status -> {
                Answer result = idempotency.execute(
                        IdempotencyApi.scope(caller, request.getMethod() + " " + request.getRequestURI()),
                        new IdempotentRequest(uuid, requestHash),
                        Answer.class,
                        () -> run(request, capture, chain));
                if (!keeps(result.status(), marker) || status.isRollbackOnly()) {
                    status.setRollbackOnly();
                }
                return result;
            }));
        } catch (DomainException e) {
            writer.write(request, response, e.code(), e.getMessage());
            return;
        }
        response.setStatus(answer.status());
        if (answer.contentType() != null) {
            response.setContentType(answer.contentType());
        }
        if (answer.location() != null) {
            response.setHeader(HttpHeaders.LOCATION, answer.location());
        }
        response.getOutputStream().write(answer.body().getBytes(StandardCharsets.UTF_8));
    }

    private static Answer run(HttpServletRequest request, ContentCachingResponseWrapper capture, FilterChain chain) {
        try {
            chain.doFilter(request, capture);
        } catch (IOException | ServletException e) {
            throw new IllegalStateException(e);
        }
        return new Answer(
                capture.getStatus(),
                capture.getContentType(),
                capture.getHeader(HttpHeaders.LOCATION),
                new String(capture.getContentAsByteArray(), StandardCharsets.UTF_8));
    }

    private static boolean keeps(int status, Idempotent marker) {
        return status / 100 == 2 || (marker.refusals() && status / 100 == 4 && status != 429);
    }

    private static @Nullable UUID caller() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        try {
            return UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private @Nullable Idempotent markerOf(HttpServletRequest request) {
        try {
            HandlerExecutionChain found = handlers.getHandler(request);
            return found != null && found.getHandler() instanceof HandlerMethod method
                    ? method.getMethodAnnotation(Idempotent.class)
                    : null;
        } catch (Exception e) {
            return null;
        }
    }
}
