package com.example.demo.shipping.converter;

import com.example.demo.shipping.dto.request.ShipmentItemRequest;
import com.example.demo.shipping.dto.response.ShipmentItemResponse;
import com.example.demo.shipping.entity.ShipmentItem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ShipmentItemConverter {

    public ShipmentItem toEntity(ShipmentItemRequest shipmentItemRequest) {
        ShipmentItem shipmentItem = new ShipmentItem();
        shipmentItem.setQuantity(shipmentItemRequest.getQuantity());
        return shipmentItem;
    }

    public ShipmentItemResponse toResponse(ShipmentItem shipmentItem) {
        ShipmentItemResponse shipmentItemResponse = new ShipmentItemResponse();
        shipmentItemResponse.setId(shipmentItem.getId());
        shipmentItemResponse.setQuantity(shipmentItem.getQuantity());
        shipmentItemResponse.setShipmentId(
            shipmentItem.getShipment() == null ? null : shipmentItem.getShipment().getId()
        );
        shipmentItemResponse.setOrderItemId(
            shipmentItem.getOrderItem() == null ? null : shipmentItem.getOrderItem().getId()
        );
        return shipmentItemResponse;
    }

    public List<ShipmentItemResponse> toResponseList(List<ShipmentItem> shipmentItems) {
        return shipmentItems.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            ShipmentItemRequest shipmentItemRequest,
            ShipmentItem shipmentItem
    ) {
        shipmentItem.setQuantity(shipmentItemRequest.getQuantity());
    }
}
