package com.example.demo.returnrequest.converter;

import com.example.demo.returnrequest.dto.request.ReturnItemRequest;
import com.example.demo.returnrequest.dto.response.ReturnItemResponse;
import com.example.demo.returnrequest.entity.ReturnItem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ReturnItemConverter {

    public ReturnItem toEntity(ReturnItemRequest returnItemRequest) {
        ReturnItem returnItem = new ReturnItem();
        returnItem.setQuantity(returnItemRequest.getQuantity());
        returnItem.setItemCondition(returnItemRequest.getItemCondition());
        return returnItem;
    }

    public ReturnItemResponse toResponse(ReturnItem returnItem) {
        ReturnItemResponse returnItemResponse = new ReturnItemResponse();
        returnItemResponse.setId(returnItem.getId());
        returnItemResponse.setQuantity(returnItem.getQuantity());
        returnItemResponse.setItemCondition(returnItem.getItemCondition());
        returnItemResponse.setReturnRequestId(
            returnItem.getReturnRequest() == null ? null : returnItem.getReturnRequest().getId()
        );
        returnItemResponse.setOrderItemId(
            returnItem.getOrderItem() == null ? null : returnItem.getOrderItem().getId()
        );
        return returnItemResponse;
    }

    public List<ReturnItemResponse> toResponseList(List<ReturnItem> entities) {
        return entities.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            ReturnItemRequest returnItemRequest,
            ReturnItem returnItem
    ) {
        returnItem.setQuantity(returnItemRequest.getQuantity());
        returnItem.setItemCondition(returnItemRequest.getItemCondition());
    }
}
