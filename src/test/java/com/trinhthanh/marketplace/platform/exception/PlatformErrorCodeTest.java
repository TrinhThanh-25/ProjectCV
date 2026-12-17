package com.trinhthanh.marketplace.platform.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PlatformErrorCodeTest {

    @Test
    @DisplayName("The cross-cutting catalog is the api.md table plus PAYLOAD_TOO_LARGE and NOT_ACCEPTABLE (ADR-0024)")
    void catalogIsPinned() {
        // given
        Map<String, Integer> expected = new LinkedHashMap<>();
        expected.put("VALIDATION_FAILED", 400);
        expected.put("MALFORMED_REQUEST", 400);
        expected.put("AUTHENTICATION_REQUIRED", 401);
        expected.put("ACCESS_DENIED", 403);
        expected.put("NOT_FOUND", 404);
        expected.put("METHOD_NOT_ALLOWED", 405);
        expected.put("NOT_ACCEPTABLE", 406);
        expected.put("CONCURRENT_MODIFICATION", 409);
        expected.put("IDEMPOTENCY_REQUEST_IN_PROGRESS", 409);
        expected.put("PAYLOAD_TOO_LARGE", 413);
        expected.put("UNSUPPORTED_MEDIA_TYPE", 415);
        expected.put("IDEMPOTENCY_KEY_PAYLOAD_MISMATCH", 422);
        expected.put("RATE_LIMITED", 429);
        expected.put("INTERNAL_ERROR", 500);

        // when
        Map<String, Integer> actual = new LinkedHashMap<>();
        Arrays.stream(PlatformErrorCode.values()).forEach(code -> actual.put(code.name(), code.httpStatus()));

        // then
        assertThat(actual).containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    @DisplayName("Every code has an English description")
    void everyCodeIsDescribed() {
        // when / then
        assertThat(PlatformErrorCode.values())
                .allSatisfy(code -> assertThat(code.description()).isNotBlank());
    }
}
