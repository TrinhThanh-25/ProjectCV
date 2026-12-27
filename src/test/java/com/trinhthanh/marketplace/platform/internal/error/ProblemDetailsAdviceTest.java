package com.trinhthanh.marketplace.platform.internal.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.identity.api.Role;
import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.platform.internal.paging.PagingArgumentResolver;
import com.trinhthanh.marketplace.testsupport.ProbeController;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.filter.OncePerRequestFilter;

class ProblemDetailsAdviceTest {

    private static final String PROBLEM_JSON = "application/problem+json";

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        CurrentUserApi caller = new CurrentUserApi() {
            @Override
            public UserId id() {
                return new UserId(UUID.fromString("0198a5b0-0000-7000-8000-000000000001"));
            }

            @Override
            public Set<Role> roles() {
                return Set.of(Role.BUYER);
            }

            @Override
            public SessionId sessionId() {
                return new SessionId(UUID.fromString("0198a5b0-0000-7000-8000-000000000002"));
            }
        };
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new ProbeController(caller))
                .setControllerAdvice(new ProblemDetailsAdvice())
                .setCustomArgumentResolvers(new PagingArgumentResolver())
                .setValidator(validator)
                .build();
    }

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    private ResultActions problem(ResultActions result, int status, String code) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(jsonPath("$.code").value(code));
    }

    @Test
    @DisplayName("A failed bean validation is 400 VALIDATION_FAILED with the fields in errors[]")
    void beanValidationFailure() throws Exception {
        // when
        ResultActions result = mvc.perform(post("/api/v1/me/named")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\",\"rating\":9}"));

        // then
        problem(result, 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.instance").value("/api/v1/me/named"))
                .andExpect(jsonPath("$.errors.length()").value(2))
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].message").isNotEmpty())
                .andExpect(jsonPath("$.errors[1].field").value("rating"));
    }

    @Test
    @DisplayName("A failed request parameter constraint is 400 VALIDATION_FAILED")
    void parameterValidationFailure() throws Exception {
        // when
        ResultActions result = mvc.perform(get("/api/v1/me/param-validation").param("count", "0"));

        // then
        problem(result, 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.errors[0].field").value("count"));
    }

    @Test
    @DisplayName("Unreadable JSON is 400 MALFORMED_REQUEST")
    void unreadableJson() throws Exception {
        // when
        ResultActions result = mvc.perform(
                post("/api/v1/me/named").contentType(MediaType.APPLICATION_JSON).content("{not json"));

        // then
        problem(result, 400, "MALFORMED_REQUEST");
    }

    @Test
    @DisplayName("A type mismatch is 400 MALFORMED_REQUEST")
    void typeMismatch() throws Exception {
        // when
        ResultActions result = mvc.perform(get("/api/v1/me/param-validation").param("count", "many"));

        // then
        problem(result, 400, "MALFORMED_REQUEST");
    }

    @Test
    @DisplayName("A missing request parameter is 400 MALFORMED_REQUEST")
    void missingParameter() throws Exception {
        // when
        ResultActions result = mvc.perform(get("/api/v1/me/param-validation"));

        // then
        problem(result, 400, "MALFORMED_REQUEST");
    }

    @Test
    @DisplayName("No matching route is 404 NOT_FOUND")
    void noRoute() throws Exception {
        // when
        ResultActions result = mvc.perform(get("/api/v1/me/no-such-route"));

        // then
        problem(result, 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("A method the route does not support is 405 METHOD_NOT_ALLOWED, and keeps the Allow header")
    void wrongMethod() throws Exception {
        // when
        ResultActions result = mvc.perform(delete("/api/v1/me/whoami"));

        // then
        problem(result, 405, "METHOD_NOT_ALLOWED").andExpect(header().string("Allow", "GET"));
    }

    @Test
    @DisplayName("A content type the route does not consume is 415 UNSUPPORTED_MEDIA_TYPE")
    void unsupportedMediaType() throws Exception {
        // when
        ResultActions result = mvc.perform(
                post("/api/v1/me/named").contentType(MediaType.TEXT_PLAIN).content("hello"));

        // then
        problem(result, 415, "UNSUPPORTED_MEDIA_TYPE");
    }

    @Test
    @DisplayName("A response format the route cannot produce is 406 NOT_ACCEPTABLE")
    void notAcceptable() throws Exception {
        // when
        ResultActions result = mvc.perform(get("/api/v1/me/only-json").accept(MediaType.APPLICATION_XML));

        // then
        problem(result, 406, "NOT_ACCEPTABLE");
    }

    @Test
    @DisplayName("A body that went past the size limit while it was read is 413 PAYLOAD_TOO_LARGE")
    void bodyTooLargeWhileReading() throws Exception {
        // given: a filter that makes the body stream fail the way the size limit filter does
        MockMvc failingBody = MockMvcBuilders.standaloneSetup(new ProbeController(null))
                .setControllerAdvice(new ProblemDetailsAdvice())
                .addFilters(new OncePerRequestFilter() {
                    @Override
                    protected void doFilterInternal(
                            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                            throws ServletException, IOException {
                        chain.doFilter(new FailingRequest(request), response);
                    }
                })
                .build();

        // when
        ResultActions result = failingBody.perform(
                post("/api/v1/me/named").contentType(MediaType.APPLICATION_JSON).content("{}"));

        // then
        problem(result, 413, "PAYLOAD_TOO_LARGE");
    }

    @Test
    @DisplayName("A domain exception answers with its own code and status")
    void domainException() throws Exception {
        // when
        ResultActions result = mvc.perform(get("/api/v1/me/conflict"));

        // then
        problem(result, 409, "PROBE_CONFLICT").andExpect(jsonPath("$.detail").value("The probe is taken."));
    }

    @Test
    @DisplayName("A domain exception's response headers are written onto the problem response")
    void domainExceptionHeaders() throws Exception {
        // when
        ResultActions result = mvc.perform(get("/api/v1/me/busy"));

        // then
        problem(result, 429, "PROBE_BUSY")
                .andExpect(header().string("Retry-After", "30"))
                .andExpect(header().string("X-Probe", "busy"));
    }

    @Test
    @DisplayName("A domain exception's extension members are written into the problem body")
    void domainExceptionProperties() throws Exception {
        // when
        ResultActions result = mvc.perform(get("/api/v1/me/listed"));

        // then
        problem(result, 409, "PROBE_CONFLICT")
                .andExpect(jsonPath("$.items[0].name").value("first"));
    }

    @Test
    @DisplayName("A missing domain resource answers with its module's 404 code")
    void resourceNotFound() throws Exception {
        // when
        ResultActions result = mvc.perform(get("/api/v1/me/missing"));

        // then
        problem(result, 404, "PROBE_NOT_FOUND").andExpect(jsonPath("$.detail").value("Probe 7 does not exist."));
    }

    @Test
    @DisplayName("An optimistic-lock conflict is 409 CONCURRENT_MODIFICATION")
    void optimisticLock() throws Exception {
        // when
        ResultActions result = mvc.perform(get("/api/v1/me/stale"));

        // then
        problem(result, 409, "CONCURRENT_MODIFICATION");
    }

    @Test
    @DisplayName("An unexpected failure is 500 INTERNAL_ERROR and does not leak its message")
    void unexpectedFailure() throws Exception {
        // when
        ResultActions result = mvc.perform(get("/api/v1/me/boom"));

        // then
        problem(result, 500, "INTERNAL_ERROR")
                .andExpect(jsonPath("$.detail").value("Something went wrong on our side."));
    }

    @Test
    @DisplayName("An IllegalArgumentException is not mapped to a 4xx: it is a bug, so 500 INTERNAL_ERROR")
    void illegalArgumentIsNotMapped() throws Exception {
        // when
        ResultActions result = mvc.perform(get("/api/v1/me/illegal-argument"));

        // then
        problem(result, 500, "INTERNAL_ERROR");
    }

    @Test
    @DisplayName("The trace ID is on the response when the request has one, and absent when it has none")
    void traceId() throws Exception {
        // when / then
        problem(mvc.perform(get("/api/v1/me/boom")), 500, "INTERNAL_ERROR")
                .andExpect(jsonPath("$.traceId").doesNotExist());

        MDC.put("traceId", "4bf92f3577b34da6a3ce929d0e0e4736");
        problem(mvc.perform(get("/api/v1/me/boom")), 500, "INTERNAL_ERROR")
                .andExpect(jsonPath("$.traceId").value("4bf92f3577b34da6a3ce929d0e0e4736"));
    }

    /** A request whose body stream always fails like the size limit does. */
    private static final class FailingRequest extends HttpServletRequestWrapper {

        FailingRequest(HttpServletRequest request) {
            super(request);
        }

        @Override
        public ServletInputStream getInputStream() {
            return new ServletInputStream() {
                @Override
                public int read() throws IOException {
                    throw new RequestBodyTooLargeException(10);
                }

                @Override
                public int read(byte[] buffer, int offset, int length) throws IOException {
                    throw new RequestBodyTooLargeException(10);
                }

                @Override
                public boolean isFinished() {
                    return false;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener readListener) {
                    // Blocking reads only.
                }
            };
        }
    }
}
