package com.example.demo.returnrequest.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.demo.returnrequest.converter.ReturnRequestConverter;
import com.example.demo.returnrequest.converter.ReturnItemConverter;
import com.example.demo.payment.converter.RefundConverter;
import com.example.demo.returnrequest.dto.request.ReturnRequestRequest;
import com.example.demo.returnrequest.dto.response.ReturnItemResponse;
import com.example.demo.payment.dto.response.RefundResponse;
import com.example.demo.returnrequest.entity.ReturnItem;
import com.example.demo.payment.entity.Refund;
import com.example.demo.returnrequest.repository.ReturnItemRepository;
import com.example.demo.payment.repository.RefundRepository;
import com.example.demo.returnrequest.dto.response.ReturnRequestResponse;
import com.example.demo.returnrequest.entity.ReturnRequest;
import com.example.demo.returnrequest.enums.ReturnRequestStatus;
import com.example.demo.returnrequest.repository.ReturnRequestRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.order.repository.OrderRepository;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.UserRepository;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReturnRequestServiceImpl implements ReturnRequestService {
    private final ReturnRequestRepository returnRequestRepository;
    private final ReturnItemRepository returnItemRepository;
    private final RefundRepository refundRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final ReturnRequestConverter returnRequestConverter;
    private final ReturnItemConverter returnItemConverter;
    private final RefundConverter refundConverter;

    public ReturnRequestServiceImpl(
            ReturnRequestRepository returnRequestRepository,
            ReturnItemRepository returnItemRepository,
            RefundRepository refundRepository,
            UserRepository userRepository,
            OrderRepository orderRepository,
            ReturnRequestConverter returnRequestConverter,
            ReturnItemConverter returnItemConverter,
            RefundConverter refundConverter) {
        this.returnRequestRepository = returnRequestRepository;
        this.returnItemRepository = returnItemRepository;
        this.refundRepository = refundRepository;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.returnRequestConverter = returnRequestConverter;
        this.returnItemConverter = returnItemConverter;
        this.refundConverter = refundConverter;
    }

    @Override
    public List<ReturnRequestResponse> getOrderReturnRequests(Long userId, Long orderId) {
        getUser(userId);
        orderRepository.findByCheckoutUserIdAndId(userId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        List<ReturnRequest> returnRequests =
                returnRequestRepository.findByOrderCheckoutUserIdAndOrderId(userId, orderId);
        return returnRequestConverter.toResponseList(returnRequests);
    }

    @Override
    @Transactional
    public ReturnRequestResponse createReturnRequest(
            Long userId,
            ReturnRequestRequest returnRequestRequest) {
        getUser(userId);
        ReturnRequest request = returnRequestConverter.toEntity(returnRequestRequest);
        request = returnRequestRepository.save(request);
        return returnRequestConverter.toResponse(request);
    }

    @Override
    public List<ReturnRequestResponse> getReturnRequests(Long userId) {
        getUser(userId);
        return returnRequestConverter.toResponseList(returnRequestRepository.findByOrderCheckoutUserId(
                userId
        ));
    }

    @Override
    public ReturnRequestResponse getReturnRequestById(Long userId, Long returnRequestId) {
        getUser(userId);
        ReturnRequest request = returnRequestRepository.findByOrderCheckoutUserIdAndId(
                userId,
                returnRequestId
        )
                .orElseThrow(() -> new ResourceNotFoundException("Return request not found"));
        return returnRequestConverter.toResponse(request);
    }

    @Override
    @Transactional
    public ReturnRequestResponse cancelReturnRequest(Long userId, Long returnRequestId) {
        getUser(userId);
        ReturnRequest request = returnRequestRepository.findByOrderCheckoutUserIdAndId(
                userId,
                returnRequestId
        )
                .orElseThrow(() -> new ResourceNotFoundException("Return request not found"));
        request.setRequestStatus(ReturnRequestStatus.CANCELLED);
        ReturnRequest savedRequest = returnRequestRepository.save(request);
        return returnRequestConverter.toResponse(savedRequest);
    }

    @Override
    public List<ReturnItemResponse> getReturnItems(Long userId, Long returnRequestId) {
        getUser(userId);
        getReturnRequest(userId, returnRequestId);
        List<ReturnItem> items = returnItemRepository.findByReturnRequestOrderCheckoutUserIdAndReturnRequestId(
                userId,
                returnRequestId
        );
        return items.stream().map(returnItemConverter::toResponse).toList();
    }

    @Override
    public List<RefundResponse> getReturnRefunds(Long userId, Long returnRequestId) {
        getUser(userId);
        getReturnRequest(userId, returnRequestId);
        List<Refund> refunds = refundRepository.findByReturnRequestOrderCheckoutUserIdAndReturnRequestId(
                userId,
                returnRequestId
        );
        return refundConverter.toResponseList(refunds);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private ReturnRequest getReturnRequest(Long userId, Long returnRequestId) {
        return returnRequestRepository.findByOrderCheckoutUserIdAndId(userId, returnRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Return request not found"));
    }
}
