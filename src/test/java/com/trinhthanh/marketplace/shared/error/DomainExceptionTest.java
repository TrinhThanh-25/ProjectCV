package com.trinhthanh.marketplace.shared.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DomainExceptionTest {

    private enum TestCode implements ErrorCode {
        TEST_NOT_FOUND(404, "The thing does not exist."),
        TEST_CONFLICT(409, "The thing is in the way.");

        private final int httpStatus;
        private final String description;

        TestCode(int httpStatus, String description) {
            this.httpStatus = httpStatus;
            this.description = description;
        }

        @Override
        public int httpStatus() {
            return httpStatus;
        }

        @Override
        public String description() {
            return description;
        }
    }

    @Test
    @DisplayName("Carries its code and detail, and is unchecked")
    void carriesCodeAndDetail() {
        // when
        DomainException exception = new DomainException(TestCode.TEST_CONFLICT, "It is taken.");

        // then
        assertThat(exception.code()).isEqualTo(TestCode.TEST_CONFLICT);
        assertThat(exception.code().name()).isEqualTo("TEST_CONFLICT");
        assertThat(exception.getMessage()).isEqualTo("It is taken.");
        assertThat(exception).isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("Without a detail, the detail is the code's description")
    void defaultsDetailToDescription() {
        // when
        DomainException exception = new DomainException(TestCode.TEST_CONFLICT);

        // then
        assertThat(exception.getMessage()).isEqualTo("The thing is in the way.");
        assertThat(exception.responseHeaders()).isEmpty();
    }

    @Test
    @DisplayName("Without a detail but with headers, it keeps the headers and uses the code's description")
    void defaultsDetailAndKeepsHeaders() {
        // when
        DomainException exception = new DomainException(TestCode.TEST_CONFLICT, Map.of("Retry-After", "5"));

        // then
        assertThat(exception.getMessage()).isEqualTo("The thing is in the way.");
        assertThat(exception.responseHeaders()).containsEntry("Retry-After", "5");
    }

    @Test
    @DisplayName("ResourceNotFoundException accepts a 404 code")
    void acceptsNotFoundCode() {
        // when
        ResourceNotFoundException exception = new ResourceNotFoundException(TestCode.TEST_NOT_FOUND, "No such thing.");

        // then
        assertThat(exception.code()).isEqualTo(TestCode.TEST_NOT_FOUND);
        assertThat(exception).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("ResourceNotFoundException rejects a code that is not 404")
    void rejectsOtherStatus() {
        // when / then
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ResourceNotFoundException(TestCode.TEST_CONFLICT, "No such thing."))
                .withMessageContaining("TEST_CONFLICT");
    }
}
