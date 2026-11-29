package com.example.demo.ratelimit.filter;

import com.example.demo.common.response.ApiError;
import com.example.demo.ratelimit.model.RateLimitDecision;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class RateLimitResponseWriter {

    private final ObjectMapper objectMapper;

    public RateLimitResponseWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void reject(HttpServletRequest request, HttpServletResponse response, RateLimitDecision decision)
        throws IOException {
        Duration delay = decision.retryAfter();
        long seconds = delay.getSeconds() + (delay.getNano() == 0 ? 0 : 1);
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(seconds));
        writeError(request, response, HttpStatus.TOO_MANY_REQUESTS, "Request rate limit exceeded");
    }

    public void unavailable(HttpServletRequest request, HttpServletResponse response) throws IOException {
        writeError(request, response, HttpStatus.SERVICE_UNAVAILABLE, "Request rate limiting is unavailable");
    }

    private void writeError(
        HttpServletRequest request, HttpServletResponse response, HttpStatus status, String message
    ) throws IOException {
        response.setStatus(status.value());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), new ApiError(
            Instant.now(), status.value(), status.getReasonPhrase(),
            message, request.getRequestURI(), Map.of()
        ));
    }
}
