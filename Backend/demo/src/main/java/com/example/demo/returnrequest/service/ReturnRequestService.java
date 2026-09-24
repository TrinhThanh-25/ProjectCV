package com.example.demo.returnrequest.service;

import java.util.List;

import com.example.demo.returnrequest.dto.response.ReturnRequestResponse;
import com.example.demo.returnrequest.dto.request.ReturnRequestRequest;
import com.example.demo.returnrequest.dto.response.ReturnItemResponse;
import com.example.demo.payment.dto.response.RefundResponse;

public interface ReturnRequestService {
    List<ReturnRequestResponse> getOrderReturnRequests(Long userId, Long orderId);

    ReturnRequestResponse createReturnRequest(Long userId, ReturnRequestRequest returnRequestRequest);

    List<ReturnRequestResponse> getReturnRequests(Long userId);

    ReturnRequestResponse getReturnRequestById(Long userId, Long returnRequestId);

    ReturnRequestResponse cancelReturnRequest(Long userId, Long returnRequestId);

    List<ReturnItemResponse> getReturnItems(Long userId, Long returnRequestId);

    List<RefundResponse> getReturnRefunds(Long userId, Long returnRequestId);
}
