package com.trinhthanh.marketplace.platform.internal.paging;

import com.trinhthanh.marketplace.platform.internal.error.FieldViolation;
import com.trinhthanh.marketplace.platform.internal.error.ParameterException;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import com.trinhthanh.marketplace.shared.paging.PageSize;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Binds {@link OffsetPageRequest} ({@code ?page=0&size=20}) and {@link KeysetPageRequest}
 * ({@code ?cursor=...&size=20}) controller parameters and checks the bounds of api.md#pagination before the shared
 * records are built, so their {@link IllegalArgumentException} backstop never has to reach the advice.
 *
 * <ul>
 *   <li>A number outside its range is a 400 {@code VALIDATION_FAILED} with {@code errors[]}.
 *   <li>A value that is not a whole number is a type mismatch, so a 400 {@code MALFORMED_REQUEST}.
 * </ul>
 *
 * Controllers document the parameters with springdoc's {@code @ParameterObject}.
 */
public final class PagingArgumentResolver implements HandlerMethodArgumentResolver {

    static final String PAGE = "page";
    static final String SIZE = "size";
    static final String CURSOR = "cursor";

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        Class<?> type = parameter.getParameterType();
        return OffsetPageRequest.class.equals(type) || KeysetPageRequest.class.equals(type);
    }

    @Override
    public @Nullable Object resolveArgument(
            MethodParameter parameter,
            @Nullable ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            @Nullable WebDataBinderFactory binderFactory) {
        List<FieldViolation> violations = new ArrayList<>();
        boolean offset = OffsetPageRequest.class.equals(parameter.getParameterType());
        long page = 0;
        if (offset) {
            page = number(webRequest, PAGE, parameter, 0);
            // The shared record holds an int, so a larger page would wrap around and surface as a 500.
            if (page < 0 || page > Integer.MAX_VALUE) {
                violations.add(new FieldViolation(PAGE, "must be between 0 and " + Integer.MAX_VALUE));
            }
        }
        long size = number(webRequest, SIZE, parameter, PageSize.DEFAULT);
        if (size < 1 || size > PageSize.MAX) {
            violations.add(new FieldViolation(SIZE, "must be between 1 and " + PageSize.MAX));
        }
        if (!violations.isEmpty()) {
            throw new ParameterException("Invalid paging parameters.", violations);
        }
        return offset
                ? new OffsetPageRequest((int) page, (int) size)
                : new KeysetPageRequest(webRequest.getParameter(CURSOR), (int) size);
    }

    private static long number(NativeWebRequest request, String name, MethodParameter parameter, long fallback) {
        String value = request.getParameter(name);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Long.parseLong(value.strip());
        } catch (NumberFormatException e) {
            throw new MethodArgumentTypeMismatchException(value, Integer.class, name, parameter, e);
        }
    }
}
