package com.example.demo.order.converter;

import com.example.demo.order.dto.request.OrderItemRequest;
import com.example.demo.order.dto.response.OrderItemResponse;
import com.example.demo.order.entity.OrderItem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class OrderItemConverter {

    public OrderItem toEntity(OrderItemRequest orderItemRequest) {
        OrderItem orderItem = new OrderItem();
        orderItem.setProductNameSnapshot(orderItemRequest.getProductNameSnapshot());
        orderItem.setVariantOptionsSnapshot(orderItemRequest.getVariantOptionsSnapshot());
        orderItem.setUnitPriceSnapshot(orderItemRequest.getUnitPriceSnapshot());
        orderItem.setQuantity(orderItemRequest.getQuantity());
        orderItem.setDiscountAmount(orderItemRequest.getDiscountAmount());
        orderItem.setLineTotal(orderItemRequest.getLineTotal());
        return orderItem;
    }

    public OrderItemResponse toResponse(OrderItem orderItem) {
        OrderItemResponse orderItemResponse = new OrderItemResponse();
        orderItemResponse.setId(orderItem.getId());
        orderItemResponse.setProductNameSnapshot(orderItem.getProductNameSnapshot());
        orderItemResponse.setVariantOptionsSnapshot(orderItem.getVariantOptionsSnapshot());
        orderItemResponse.setUnitPriceSnapshot(orderItem.getUnitPriceSnapshot());
        orderItemResponse.setQuantity(orderItem.getQuantity());
        orderItemResponse.setDiscountAmount(orderItem.getDiscountAmount());
        orderItemResponse.setLineTotal(orderItem.getLineTotal());
        orderItemResponse.setOrderId(orderItem.getOrder() == null ? null : orderItem.getOrder().getId());
        orderItemResponse.setProductVariantId(
            orderItem.getProductVariant() == null ? null : orderItem.getProductVariant().getId()
        );
        return orderItemResponse;
    }

    public List<OrderItemResponse> toResponseList(List<OrderItem> orderItems) {
        return orderItems.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            OrderItemRequest orderItemRequest,
            OrderItem orderItem
    ) {
        orderItem.setProductNameSnapshot(orderItemRequest.getProductNameSnapshot());
        orderItem.setVariantOptionsSnapshot(orderItemRequest.getVariantOptionsSnapshot());
        orderItem.setUnitPriceSnapshot(orderItemRequest.getUnitPriceSnapshot());
        orderItem.setQuantity(orderItemRequest.getQuantity());
        orderItem.setDiscountAmount(orderItemRequest.getDiscountAmount());
        orderItem.setLineTotal(orderItemRequest.getLineTotal());
    }
}
