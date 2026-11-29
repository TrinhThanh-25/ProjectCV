package com.example.demo.cart.application;

import com.example.demo.cart.dto.request.ChangeCartItemVariantRequest;
import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.cart.repository.CartRepository;
import com.example.demo.cart.service.CartService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.idempotency.application.CurrentAuthorization;
import com.example.demo.idempotency.application.IdempotencyExecutor;
import com.example.demo.idempotency.application.ProtectedOperation;
import com.example.demo.idempotency.response.SnapshotSerializer;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CartCommandApplicationService {
    private final IdempotencyExecutor executor;
    private final CurrentAuthorization authorization;
    private final SnapshotSerializer snapshots;
    private final CartService carts;
    private final CartRepository cartRepository;

    public ResponseEntity<byte[]> changeVariant(Long principal, Long itemId,
        ChangeCartItemVariantRequest request, HttpHeaders headers) {
        return executor.execute(principal, ProtectedOperation.CHANGE_VARIANT, headers.get("Idempotency-Key"),
            Map.of("itemId", itemId, "targetProductVariantId", request.getTargetProductVariantId()), () -> {
                authorization.check(principal, ProtectedOperation.CHANGE_VARIANT);
                if (!cartRepository.existsByUserId(principal)) {
                    throw new ResourceNotFoundException("Cart not found");
                }
            }, () -> snapshots.snapshot(200, carts.changeCartItemVariant(principal, itemId, request), Map.of()))
            .toResponse();
    }
    public ResponseEntity<byte[]> checkout(Long principal, CheckoutRequest request, HttpHeaders headers) {
        return executor.execute(principal, ProtectedOperation.CHECKOUT, headers.get("Idempotency-Key"),
            Map.of("addressId", request.getAddressId(), "paymentMethod", request.getPaymentMethod().name()),
            () -> authorization.check(principal, ProtectedOperation.CHECKOUT),
            () -> snapshots.snapshot(200, carts.checkout(principal, request), Map.of())).toResponse();
    }

}
