package com.trinhthanh.marketplace.platform.internal.error;

import com.trinhthanh.marketplace.shared.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Writes a Problem Details body from servlet filters and security handlers, which run outside the MVC advice. */
@Component
public final class ProblemResponseWriter {

    /** Its own mapper: a Problem Details body holds only strings, numbers and field violations. */
    private final JsonMapper jsonMapper = JsonMapper.builder()
            .addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class)
            .build();

    public void write(HttpServletRequest request, HttpServletResponse response, ErrorCode code, @Nullable String detail)
            throws IOException {
        write(request, response, code, detail, List.of());
    }

    public void write(
            HttpServletRequest request,
            HttpServletResponse response,
            ErrorCode code,
            @Nullable String detail,
            List<FieldViolation> errors)
            throws IOException {
        ProblemDetail problem = Problems.of(code, code.httpStatus(), detail, request.getRequestURI(), errors);
        response.setStatus(code.httpStatus());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getOutputStream().write(jsonMapper.writeValueAsBytes(problem));
    }
}
