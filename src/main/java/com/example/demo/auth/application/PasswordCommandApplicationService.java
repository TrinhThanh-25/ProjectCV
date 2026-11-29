package com.example.demo.auth.application;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.service.AuthService;
import com.example.demo.idempotency.application.CurrentAuthorization;
import com.example.demo.idempotency.application.IdempotencyExecutor;
import com.example.demo.idempotency.application.ProtectedOperation;
import com.example.demo.idempotency.application.OperationInputs;
import com.example.demo.idempotency.response.SnapshotSerializer;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PasswordCommandApplicationService {
    private final IdempotencyExecutor executor;
    private final CurrentAuthorization authorization;
    private final SnapshotSerializer snapshots;
    private final AuthService authentication;

    public ResponseEntity<byte[]> change(Long principal, ChangePasswordRequest request, HttpHeaders headers) {
        return executor.execute(principal, ProtectedOperation.CHANGE_PASSWORD, headers.get("Idempotency-Key"),
            OperationInputs.of("currentPassword", request.getCurrentPassword(), "newPassword", request.getNewPassword()),
            () -> authorization.check(principal, ProtectedOperation.CHANGE_PASSWORD), () -> {
                authentication.changePassword(principal, request);
                return snapshots.snapshot(204, null, Map.of());
            }).toResponse();
    }
}
