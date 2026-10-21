package com.example.demo.common.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.common.response.ApiError;
import com.example.demo.payment.exception.PaymentProcessingException;
import java.time.Instant;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private final MockHttpServletRequest request = new MockHttpServletRequest(
        "POST",
        "/api/me/cart/checkout"
    );

    @Test
    void businessValidation_shouldReturnBadRequestWithCustomMessageAndRequestPath() {
        Instant before = Instant.now();

        ResponseEntity<ApiError> response = handler.businessValidation(
            new BusinessValidationException("No selected items"),
            request
        );

        assertError(response, HttpStatus.BAD_REQUEST, "No selected items", before);
    }

    @ParameterizedTest(name = "missing message={0} → HTTP reason phrase")
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void businessValidation_shouldUseReasonPhrase_whenExceptionMessageIsMissing(String message) {
        Instant before = Instant.now();

        ResponseEntity<ApiError> response = handler.businessValidation(
            new BusinessValidationException(message),
            request
        );

        assertError(response, HttpStatus.BAD_REQUEST, "Bad Request", before);
    }

    @Test
    void businessConflict_shouldReturnConflictWithCustomMessage() {
        Instant before = Instant.now();

        ResponseEntity<ApiError> response = handler.businessConflict(
            new BusinessConflictException("Already redeemed"),
            request
        );

        assertError(response, HttpStatus.CONFLICT, "Already redeemed", before);
    }

    @Test
    void resourceNotFound_shouldReturnNotFoundWithCustomMessage() {
        Instant before = Instant.now();

        ResponseEntity<ApiError> response = handler.resourceNotFound(
            new ResourceNotFoundException("Address not found"),
            request
        );

        assertError(response, HttpStatus.NOT_FOUND, "Address not found", before);
    }

    @ParameterizedTest(name = "{0} → sanitized internal server error")
    @MethodSource("internalFailures")
    void internalFailure_shouldHideExceptionMessageAndCause(RuntimeException exception) {
        Instant before = Instant.now();

        ResponseEntity<ApiError> response = handler.internalFailure(exception, request);

        assertError(response, HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", before);
    }

    private void assertError(
        ResponseEntity<ApiError> response,
        HttpStatus status,
        String message,
        Instant before
    ) {
        assertThat(response.getStatusCode()).isEqualTo(status);
        ApiError error = response.getBody();
        assertThat(error).isNotNull();
        assertThat(error.status()).isEqualTo(status.value());
        assertThat(error.error()).isEqualTo(status.getReasonPhrase());
        assertThat(error.message()).isEqualTo(message);
        assertThat(error.path()).isEqualTo("/api/me/cart/checkout");
        assertThat(error.timestamp()).isBetween(before, Instant.now());
        assertThat(error.fieldErrors()).isEmpty();
    }

    private static Stream<RuntimeException> internalFailures() {
        return Stream.of(
            new DataConsistencyException(
                "Private database detail",
                new IllegalStateException("SQL detail")
            ),
            new PaymentProcessingException(
                "Private provider detail",
                new IllegalStateException("Provider detail")
            )
        );
    }
}
