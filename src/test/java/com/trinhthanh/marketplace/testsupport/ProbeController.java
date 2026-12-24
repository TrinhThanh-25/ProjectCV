package com.trinhthanh.marketplace.testsupport;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.error.ErrorCode;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints that exist only in tests, one per behaviour of the request pipeline. {@code @TestComponent} keeps it out
 * of component scanning, so no other context (and not the OpenAPI drift test) sees it. Tests {@code @Import} it.
 */
@RestController
@TestComponent
public class ProbeController {

    /** A domain code for the tests. Private and nested, so the error code catalog ignores it. */
    private enum ProbeCode implements ErrorCode {
        PROBE_NOT_FOUND(404, "The probe does not exist."),
        PROBE_CONFLICT(409, "The probe is in the way."),
        PROBE_BUSY(429, "The probe is busy.");

        private final int httpStatus;
        private final String description;

        ProbeCode(int httpStatus, String description) {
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

    public record Named(
            @NotBlank String name, @Min(1) @Max(5) int rating) {}

    public record WithMoney(Money price) {}

    private final CurrentUserApi currentUser;

    public ProbeController(CurrentUserApi currentUser) {
        this.currentUser = currentUser;
    }

    @GetMapping("/api/v1/me/whoami")
    public Map<String, Object> whoami() {
        return Map.of(
                "id", currentUser.id().value().toString(),
                "roles", currentUser.roles().stream().map(Enum::name).sorted().toList(),
                "sessionId", currentUser.sessionId().value().toString());
    }

    @GetMapping("/api/v1/admin/ping")
    public Map<String, String> adminPing() {
        return Map.of("ping", "admin");
    }

    @GetMapping("/api/v1/seller/ping")
    public Map<String, String> sellerPing() {
        return Map.of("ping", "seller");
    }

    @GetMapping("/api/v1/me/method-secured")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> methodSecured() {
        return Map.of("ping", "method");
    }

    @GetMapping("/api/v1/me/boom")
    public String boom() {
        throw new IllegalStateException("kaboom");
    }

    @GetMapping("/api/v1/me/illegal-argument")
    public String illegalArgument() {
        throw new IllegalArgumentException("a bug");
    }

    @GetMapping("/api/v1/me/missing")
    public String missing() {
        throw new ResourceNotFoundException(ProbeCode.PROBE_NOT_FOUND, "Probe 7 does not exist.");
    }

    @GetMapping("/api/v1/me/conflict")
    public String conflict() {
        throw new DomainException(ProbeCode.PROBE_CONFLICT, "The probe is taken.");
    }

    @GetMapping("/api/v1/me/busy")
    public String busy() {
        throw new DomainException(
                ProbeCode.PROBE_BUSY, "The probe is busy.", Map.of(HttpHeaders.RETRY_AFTER, "30", "X-Probe", "busy"));
    }

    @GetMapping("/api/v1/me/listed")
    public String listed() {
        throw new DomainException(
                ProbeCode.PROBE_CONFLICT,
                "The probe is taken.",
                Map.of(),
                Map.of("items", List.of(Map.of("name", "first"))));
    }

    @GetMapping("/api/v1/me/stale")
    public String stale() {
        throw new OptimisticLockingFailureException("stale row");
    }

    @GetMapping("/api/v1/me/offset-page")
    public OffsetPageRequest offsetPage(OffsetPageRequest page) {
        return page;
    }

    @GetMapping("/api/v1/me/keyset-page")
    public KeysetPageRequest keysetPage(KeysetPageRequest page) {
        return page;
    }

    @GetMapping("/api/v1/me/param-validation")
    public String paramValidation(@RequestParam @Min(1) int count) {
        return "ok " + count;
    }

    @PostMapping(path = "/api/v1/me/named", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Named named(@Valid @RequestBody Named body) {
        return body;
    }

    @PostMapping(path = "/api/v1/me/prices", consumes = MediaType.APPLICATION_JSON_VALUE)
    public WithMoney prices(@RequestBody WithMoney body) {
        return body;
    }

    @GetMapping(path = "/api/v1/me/only-json", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<String> onlyJson() {
        return List.of("a");
    }
}
