package com.trinhthanh.marketplace.platform.internal.error;

import com.trinhthanh.marketplace.shared.error.ErrorCode;
import java.net.URI;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Builds every Problem Details body (api.md#errors, ADR-0019): {@code type} is {@code about:blank}, {@code title} is
 * the status phrase, and {@code code} is the only problem identity.
 */
public final class Problems {

    static final String TYPE = "type";
    static final String ABOUT_BLANK = "about:blank";
    static final String CODE = "code";
    static final String ERRORS = "errors";
    static final String TRACE_ID = "traceId";

    /** The MDC key Micrometer Tracing fills. Read here so {@code platform} needs no tracing dependency yet. */
    private static final String TRACE_ID_MDC_KEY = "traceId";

    private Problems() {}

    public static ProblemDetail of(ErrorCode code, @Nullable String detail, @Nullable String instance) {
        return of(code, code.httpStatus(), detail, instance, List.of());
    }

    static ProblemDetail of(
            ErrorCode code,
            int status,
            @Nullable String detail,
            @Nullable String instance,
            List<FieldViolation> errors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.valueOf(status), detail == null || detail.isBlank() ? code.description() : detail);
        problem.setTitle(HttpStatus.valueOf(status).getReasonPhrase());
        // Spring leaves the default type out of the JSON. ADR-0019 says every body carries it, so write it as a
        // property.
        problem.setProperty(TYPE, ABOUT_BLANK);
        setInstance(problem, instance);
        problem.setProperty(CODE, code.name());
        if (!errors.isEmpty()) {
            problem.setProperty(ERRORS, errors);
        }
        String traceId = MDC.get(TRACE_ID_MDC_KEY);
        if (traceId != null) {
            problem.setProperty(TRACE_ID, traceId);
        }
        return problem;
    }

    private static void setInstance(ProblemDetail problem, @Nullable String instance) {
        if (instance == null) {
            return;
        }
        try {
            problem.setInstance(URI.create(instance));
        } catch (IllegalArgumentException e) {
            // A request target that is not a valid URI reference is simply left out of the body.
        }
    }
}
