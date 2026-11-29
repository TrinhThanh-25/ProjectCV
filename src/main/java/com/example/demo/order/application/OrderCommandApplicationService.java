package com.example.demo.order.application;

import com.example.demo.idempotency.application.CurrentAuthorization;
import com.example.demo.idempotency.application.IdempotencyExecutor;
import com.example.demo.idempotency.application.ProtectedOperation;
import com.example.demo.idempotency.response.SnapshotSerializer;
import com.example.demo.order.service.OrderService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OrderCommandApplicationService {
    private final IdempotencyExecutor executor;
    private final CurrentAuthorization authorization;
    private final SnapshotSerializer snapshots;
    private final OrderService orders;

    public ResponseEntity<byte[]> pay(Long principal, Long orderId, HttpHeaders headers) {
        return executor.execute(principal, ProtectedOperation.PAY, headers.get("Idempotency-Key"),
            Map.of("orderId", orderId), () -> {
                authorization.check(principal, ProtectedOperation.PAY);
                orders.getOrderEntity(principal, orderId); // Ownership only, not payable-state validation.
            }, () -> {
                orders.payForOrder(principal, orderId);
                return snapshots.snapshot(200, null, Map.of());
            }).toResponse();
    }
}
