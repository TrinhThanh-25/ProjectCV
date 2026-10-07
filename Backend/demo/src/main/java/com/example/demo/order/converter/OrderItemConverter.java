package com.example.demo.order.converter;

import com.example.demo.order.dto.response.OrderItemResponse;
import com.example.demo.order.entity.OrderItem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class OrderItemConverter {

    public OrderItemResponse toResponse(OrderItem orderItem) {
        OrderItemResponse orderItemResponse = new OrderItemResponse();
        orderItemResponse.setId(orderItem.getId());
        orderItemResponse.setProductNameSnapshot(orderItem.getProductNameSnapshot());
        orderItemResponse.setVariantOptionsSnapshot(orderItem.getVariantOptionsSnapshot());
        orderItemResponse.setImageUrlSnapshot(orderItem.getImageUrlSnapshot());
        orderItemResponse.setUnitPriceSnapshot(orderItem.getUnitPriceSnapshot());
        orderItemResponse.setQuantity(orderItem.getQuantity());
        orderItemResponse.setDiscountAmount(orderItem.getDiscountAmount());
        orderItemResponse.setLineTotal(orderItem.getLineTotal());
        orderItemResponse.setOrderId(orderItem.getOrder() == null ? null : orderItem.getOrder().getId());
        orderItemResponse.setProductVariantId(
                orderItem.getProductVariant() == null ? null : orderItem.getProductVariant().getId()
        );
        orderItemResponse.setProductId(
                orderItem.getProductVariant() == null
                                || orderItem.getProductVariant().getProduct() == null
                        ? null
                        : orderItem.getProductVariant().getProduct().getId()
        );
        orderItemResponse.setReviewId(
                orderItem.getReview() == null ? null : orderItem.getReview().getId()
        );
        return orderItemResponse;
    }

    public List<OrderItemResponse> toResponseList(List<OrderItem> orderItems) {
        return orderItems.stream().map(this::toResponse).toList();
    }

}
