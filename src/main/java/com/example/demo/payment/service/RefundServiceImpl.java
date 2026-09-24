package com.example.demo.payment.service;

import com.example.demo.payment.converter.RefundConverter;
import com.example.demo.payment.dto.response.RefundResponse;
import com.example.demo.payment.entity.Refund;
import com.example.demo.payment.repository.RefundRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.order.repository.OrderRepository;
import com.example.demo.user.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class RefundServiceImpl implements RefundService {
    private final RefundRepository refundRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final RefundConverter refundConverter;

    public RefundServiceImpl(
            RefundRepository refundRepository,
            UserRepository userRepository,
            OrderRepository orderRepository,
            RefundConverter refundConverter) {
        this.refundRepository = refundRepository;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.refundConverter = refundConverter;
    }

    @Override
    public List<RefundResponse> getOrderRefunds(Long userId, Long orderId) {
        userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        orderRepository.findByCheckoutUserIdAndId(userId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        List<Refund> refunds = refundRepository.findByOrderCheckoutUserIdAndOrderId(userId, orderId);
        return refundConverter.toResponseList(refunds);
    }
}
