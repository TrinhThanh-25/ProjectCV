package com.example.demo.returnrequest.converter;

import com.example.demo.returnrequest.dto.request.ReturnRequestRequest;
import com.example.demo.returnrequest.dto.response.ReturnRequestResponse;
import com.example.demo.returnrequest.entity.ReturnRequest;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ReturnRequestConverter {

    public ReturnRequest toEntity(ReturnRequestRequest returnRequestRequest) {
        ReturnRequest returnRequest = new ReturnRequest();
        returnRequest.setReason(returnRequestRequest.getReason());
        returnRequest.setRequestStatus(returnRequestRequest.getRequestStatus());
        returnRequest.setRequestedAt(returnRequestRequest.getRequestedAt());
        returnRequest.setAcceptedAt(returnRequestRequest.getAcceptedAt());
        return returnRequest;
    }

    public ReturnRequestResponse toResponse(ReturnRequest returnRequest) {
        ReturnRequestResponse returnRequestResponse = new ReturnRequestResponse();
        returnRequestResponse.setId(returnRequest.getId());
        returnRequestResponse.setReason(returnRequest.getReason());
        returnRequestResponse.setRequestStatus(returnRequest.getRequestStatus());
        returnRequestResponse.setRequestedAt(returnRequest.getRequestedAt());
        returnRequestResponse.setAcceptedAt(returnRequest.getAcceptedAt());
        returnRequestResponse.setOrderId(
            returnRequest.getOrder() == null ? null : returnRequest.getOrder().getId()
        );
        return returnRequestResponse;
    }

    public List<ReturnRequestResponse> toResponseList(List<ReturnRequest> returnRequests) {
        return returnRequests.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            ReturnRequestRequest returnRequestRequest,
            ReturnRequest returnRequest
    ) {
        returnRequest.setReason(returnRequestRequest.getReason());
        returnRequest.setRequestStatus(returnRequestRequest.getRequestStatus());
        returnRequest.setRequestedAt(returnRequestRequest.getRequestedAt());
        returnRequest.setAcceptedAt(returnRequestRequest.getAcceptedAt());
    }
}
