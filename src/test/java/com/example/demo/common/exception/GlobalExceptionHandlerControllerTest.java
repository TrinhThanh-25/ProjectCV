package com.example.demo.common.exception;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.auth.dto.request.RegisterRequest;
import com.example.demo.auth.exception.InvalidRefreshTokenException;
import com.example.demo.config.ControllerTestSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@WebMvcTest(GlobalExceptionHandlerControllerTest.ProbeController.class)
@Import(GlobalExceptionHandlerControllerTest.ProbeController.class)
class GlobalExceptionHandlerControllerTest extends ControllerTestSupport {
    @ParameterizedTest
    @CsvSource({
        "business, 400, Invalid operation",
        "conflict, 409, Already exists",
        "missing, 404, Entity not found",
        "authentication, 401, Authentication failed",
        "authentication-service, 500, Internal server error",
        "refresh, 401, Refresh token is invalid or expired",
        "denied, 403, Access denied",
        "integrity, 409, Data conflict",
        "optimistic-lock, 409, Data conflict",
        "unexpected, 500, Internal server error",
        "response-status, 422, Unprocessable Content"
    })
    void failure_shouldReturnApiErrorForException(String kind, int code, String message) throws Exception {
        mvc.perform(get("/api/error-test/failure/{kind}", kind))
            .andExpect(status().is(code))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.status").value(code))
            .andExpect(jsonPath("$.timestamp").isNotEmpty())
            .andExpect(jsonPath("$.error").isNotEmpty())
            .andExpect(jsonPath("$.path").value("/api/error-test/failure/" + kind))
            .andExpect(jsonPath("$.message").value(message))
            .andExpect(jsonPath("$.fieldErrors").isEmpty())
            .andExpect(content().string(not(containsString("private-detail"))));
    }

    @Test
    void requestBody_shouldReturnFieldErrorsWithoutRejectedPassword() throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("alice");
        request.setPassword("private-detail".repeat(6));

        mvc.perform(post("/api/error-test/body").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"))
            .andExpect(jsonPath("$.fieldErrors.password").isString())
            .andExpect(content().string(not(containsString(request.getPassword()))));
    }

    @Test
    void requestBody_shouldReturnBadRequestForMalformedJson() throws Exception {
        mvc.perform(post("/api/error-test/body").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"private-detail\","))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Bad Request"))
            .andExpect(jsonPath("$.fieldErrors").isEmpty())
            .andExpect(content().string(not(containsString("private-detail"))));
    }

    @Test
    void requestBody_shouldReturnBadRequestForMissingBody() throws Exception {
        mvc.perform(post("/api/error-test/body").with(csrf()).contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void parameter_shouldReturnBadRequestForMissingRequiredParameter() throws Exception {
        mvc.perform(get("/api/error-test/parameter"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.quantity").value("Required parameter is missing"));
    }

    @Test
    void parameter_shouldReturnBadRequestForTypeMismatch() throws Exception {
        mvc.perform(get("/api/error-test/parameter").param("quantity", "private-detail"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.quantity").value("Invalid value"))
            .andExpect(content().string(not(containsString("private-detail"))));
    }

    @Test
    void parameter_shouldReturnBadRequestForMethodConstraint() throws Exception {
        mvc.perform(get("/api/error-test/parameter").param("quantity", "0"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"))
            .andExpect(jsonPath("$.fieldErrors.quantity").isString());
    }

    @Test
    void returnValue_shouldHideInvalidServerValue() throws Exception {
        mvc.perform(get("/api/error-test/return-value"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.message").value("Internal server error"))
            .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void unsupportedMethod_shouldPreserveAllowHeader() throws Exception {
        mvc.perform(post("/api/error-test/parameter").with(csrf()))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(header().string("Allow", containsString("GET")))
            .andExpect(jsonPath("$.status").value(405));
    }

    @Test
    void unsupportedContentType_shouldReturnApiError() throws Exception {
        mvc.perform(post("/api/error-test/body").with(csrf())
                .contentType(MediaType.TEXT_PLAIN).content("private-detail"))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(jsonPath("$.status").value(415))
            .andExpect(content().string(not(containsString("private-detail"))));
    }

    @Test
    void missingRoute_shouldReturnApiError() throws Exception {
        mvc.perform(get("/api/error-test/not-found"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.path").value("/api/error-test/not-found"));
    }

    @RestController
    @RequestMapping("/api/error-test")
    static class ProbeController {
        @GetMapping("/failure/{kind}")
        public void failure(@PathVariable String kind) {
            throw switch (kind) {
                case "business" -> new BusinessValidationException("Invalid operation");
                case "conflict" -> new BusinessConflictException("Already exists");
                case "missing" -> new ResourceNotFoundException("Entity not found");
                case "authentication" -> new BadCredentialsException("private-detail");
                case "authentication-service" -> new InternalAuthenticationServiceException("private-detail");
                case "refresh" -> new InvalidRefreshTokenException();
                case "denied" -> new AccessDeniedException("private-detail");
                case "integrity" -> new DataIntegrityViolationException("private-detail");
                case "optimistic-lock" -> new OptimisticLockingFailureException("private-detail");
                case "response-status" -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "private-detail");
                default -> new IllegalStateException("private-detail");
            };
        }

        @PostMapping("/body")
        public void body(@Valid @RequestBody RegisterRequest request) {}

        @GetMapping("/parameter")
        public int parameter(@RequestParam @Positive int quantity) {
            return quantity;
        }

        @GetMapping("/return-value")
        @Positive
        public int returnValue() {
            return -1;
        }
    }
}
