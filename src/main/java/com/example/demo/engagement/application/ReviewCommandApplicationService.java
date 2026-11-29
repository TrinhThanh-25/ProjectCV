package com.example.demo.engagement.application;

import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.service.ReviewService;
import com.example.demo.idempotency.application.CurrentAuthorization;
import com.example.demo.idempotency.application.IdempotencyExecutor;
import com.example.demo.idempotency.application.ProtectedOperation;
import com.example.demo.idempotency.application.OperationInputs;
import com.example.demo.idempotency.response.SnapshotSerializer;
import com.example.demo.order.service.OrderItemService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ReviewCommandApplicationService {
    private final IdempotencyExecutor executor;
    private final CurrentAuthorization authorization;
    private final SnapshotSerializer snapshots;
    private final ReviewService reviews;
    private final OrderItemService orderItems;

    public ResponseEntity<byte[]> create(Long principal, Long orderId, Long itemId,
        ReviewRequest request, HttpHeaders headers) {
        return executor.execute(principal, ProtectedOperation.CREATE_REVIEW, headers.get("Idempotency-Key"),
            OperationInputs.of("orderId", orderId, "orderItemId", itemId, "rating", request.getRating(),
                "comment", request.getComment(), "imageIds", request.getImageIds() == null ? List.of() : request.getImageIds()),
            () -> {
                authorization.check(principal, ProtectedOperation.CREATE_REVIEW);
                orderItems.getOrderItemEntity(principal, orderId, itemId); // No duplicate/reviewable-state validation.
            }, () -> snapshots.snapshot(200, reviews.createReview(principal, orderId, itemId, request), Map.of()))
            .toResponse();
    }
}
