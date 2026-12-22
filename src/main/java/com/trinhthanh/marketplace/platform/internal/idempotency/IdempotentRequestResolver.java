package com.trinhthanh.marketplace.platform.internal.idempotency;

import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.platform.internal.error.FieldViolation;
import com.trinhthanh.marketplace.platform.internal.error.ParameterException;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Binds an {@link IdempotentRequest} controller parameter from the {@code Idempotency-Key} header (api.md). */
public final class IdempotentRequestResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return IdempotentRequest.class.equals(parameter.getParameterType());
    }

    @Override
    public @Nullable Object resolveArgument(
            MethodParameter parameter,
            @Nullable ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            @Nullable WebDataBinderFactory binderFactory) {
        Object key = webRequest.getAttribute(IdempotencyBodyFilter.KEY_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        Object hash = webRequest.getAttribute(IdempotencyBodyFilter.HASH_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (webRequest.getAttribute(IdempotencyBodyFilter.INVALID_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST) != null) {
            throw new ParameterException(
                    IdempotencyBodyFilter.INVALID_DETAIL, IdempotencyBodyFilter.INVALID_VIOLATIONS);
        }
        if (webRequest.getHeader(IdempotencyBodyFilter.HEADER) == null) {
            if (parameter.isOptional()) {
                return null;
            }
            throw new ParameterException(
                    IdempotencyBodyFilter.INVALID_DETAIL,
                    List.of(new FieldViolation(IdempotencyBodyFilter.HEADER, "is required")));
        }
        if (!(key instanceof UUID uuid) || !(hash instanceof String requestHash)) {
            throw new IllegalStateException("IdempotencyBodyFilter is not in the filter chain");
        }
        return new IdempotentRequest(uuid, requestHash);
    }
}
