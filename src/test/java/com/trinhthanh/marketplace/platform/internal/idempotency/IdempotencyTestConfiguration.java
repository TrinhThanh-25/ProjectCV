package com.trinhthanh.marketplace.platform.internal.idempotency;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.platform.api.IdempotencyApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.error.ErrorCode;
import jakarta.annotation.PostConstruct;
import java.util.UUID;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * The test-only endpoint of the idempotency tests (spec: Testing Decisions). Imported by those tests only, so no
 * other context, and not the OpenAPI drift test, sees it. It does what checkout will: one local transaction that
 * writes a business row and calls {@link IdempotencyApi}.
 */
@TestConfiguration(proxyBeanMethods = false)
@org.springframework.context.annotation.Import(IdempotencyTestConfiguration.ProbeController.class)
class IdempotencyTestConfiguration {

    record Create(String name) {}

    record Created(UUID id, String name) {}

    /** The one body value the service refuses, for "a failed request leaves no key". */
    static final String REJECTED = "rejected";

    private enum ProbeCode implements ErrorCode {
        IDEMPOTENCY_PROBE_REJECTED(422, "The probe refuses this name.");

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

    @org.springframework.context.annotation.Bean
    ProbeService probeService(JdbcTemplate jdbc, IdempotencyApi idempotency) {
        return new ProbeService(jdbc, idempotency);
    }

    static class ProbeService {

        private final JdbcTemplate jdbc;
        private final IdempotencyApi idempotency;

        ProbeService(JdbcTemplate jdbc, IdempotencyApi idempotency) {
            this.jdbc = jdbc;
            this.idempotency = idempotency;
        }

        /** The truncate listener empties every table before each test, so the table is created once. */
        @PostConstruct
        void createTable() {
            jdbc.execute("create table if not exists idempotency_probe (id uuid primary key, name text not null)");
        }

        @Transactional
        public Created create(UUID userId, IdempotentRequest request, String name) {
            return idempotency.execute(userId, request, Created.class, () -> {
                if (REJECTED.equals(name)) {
                    throw new DomainException(ProbeCode.IDEMPOTENCY_PROBE_REJECTED);
                }
                UUID id = UUID.randomUUID();
                jdbc.update("insert into idempotency_probe (id, name) values (?, ?)", id, name);
                return new Created(id, name);
            });
        }
    }

    @RestController
    @TestComponent
    static class ProbeController {

        private final ProbeService service;
        private final CurrentUserApi currentUser;

        ProbeController(ProbeService service, CurrentUserApi currentUser) {
            this.service = service;
            this.currentUser = currentUser;
        }

        @PostMapping(path = "/api/v1/me/idempotent-a", consumes = MediaType.APPLICATION_JSON_VALUE)
        ResponseEntity<Created> a(IdempotentRequest request, @RequestBody Create body) {
            return created(request, body);
        }

        @PostMapping(path = "/api/v1/me/idempotent-b", consumes = MediaType.APPLICATION_JSON_VALUE)
        ResponseEntity<Created> b(IdempotentRequest request, @RequestBody Create body) {
            return created(request, body);
        }

        private ResponseEntity<Created> created(IdempotentRequest request, Create body) {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(service.create(currentUser.id().value(), request, body.name()));
        }
    }
}
