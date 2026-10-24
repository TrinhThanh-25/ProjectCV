package com.example.demo.order.converter;

import com.example.demo.order.dto.response.OrderItemResponse;
import com.example.demo.order.entity.OrderItem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class OrderItemConverter {

    public OrderItemResponse toResponse(OrderItem orderItem) {
        return OrderItemResponse.builder()
            .id(orderItem.getId())
            .productNameSnapshot(orderItem.getProductNameSnapshot())
            .variantOptionsSnapshot(orderItem.getVariantOptionsSnapshot())
            .imageIdSnapshot(orderItem.getImageSnapshot() == null ? null : orderItem.getImageSnapshot().getId())
            .unitPriceSnapshot(orderItem.getUnitPriceSnapshot())
            .quantity(orderItem.getQuantity())
            .lineTotal(orderItem.getLineTotal())
            .orderId(orderItem.getOrder() == null ? null : orderItem.getOrder().getId())
            .productVariantId(
                orderItem.getProductVariant() == null ? null : orderItem.getProductVariant().getId()
            )
            .productId(
                orderItem.getProductVariant() == null ||
                    orderItem.getProductVariant().getProduct() == null
                    ? null
                    : orderItem.getProductVariant().getProduct().getId()
            )
            .reviewId(orderItem.getReview() == null ? null : orderItem.getReview().getId())
            .build();
    }

    public List<OrderItemResponse> toResponseList(List<OrderItem> orderItems) {
        return orderItems.stream().map(this::toResponse).toList();
    }
}
