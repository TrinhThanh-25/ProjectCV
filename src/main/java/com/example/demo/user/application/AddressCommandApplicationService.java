package com.example.demo.user.application;

import com.example.demo.idempotency.application.CurrentAuthorization;
import com.example.demo.idempotency.application.IdempotencyExecutor;
import com.example.demo.idempotency.application.ProtectedOperation;
import com.example.demo.idempotency.application.OperationInputs;
import com.example.demo.idempotency.response.SnapshotSerializer;
import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.dto.response.AddressResponse;
import com.example.demo.user.service.AddressService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AddressCommandApplicationService {
    private final IdempotencyExecutor executor;
    private final CurrentAuthorization authorization;
    private final SnapshotSerializer snapshots;
    private final AddressService addresses;

    public ResponseEntity<byte[]> create(Long principal, AddressRequest request, HttpHeaders headers) {
        return executor.execute(principal, ProtectedOperation.CREATE_ADDRESS, headers.get("Idempotency-Key"),
            OperationInputs.of("recipientName", request.getRecipientName(), "recipientPhone", request.getRecipientPhone(),
                "addressText", request.getAddressText(), "isDefault", Boolean.TRUE.equals(request.getIsDefault())),
            () -> authorization.check(principal, ProtectedOperation.CREATE_ADDRESS), () -> {
                AddressResponse response = addresses.createAddress(principal, request);
                return snapshots.snapshot(201, response,
                    Map.of(HttpHeaders.LOCATION, List.of("/api/me/addresses/" + response.getId())));
            }).toResponse();
    }
}
