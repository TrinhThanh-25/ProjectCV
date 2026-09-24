package com.example.demo.payment.service;

import com.example.demo.payment.converter.PaymentConverter;
import com.example.demo.payment.converter.RefundConverter;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.dto.response.RefundResponse;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.entity.Refund;
import com.example.demo.payment.repository.PaymentRepository;
import com.example.demo.payment.repository.RefundRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentServiceImpl implements PaymentService {
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final UserRepository userRepository;
    private final PaymentConverter paymentConverter;
    private final RefundConverter refundConverter;

    public PaymentServiceImpl(
            PaymentRepository paymentRepository,
            RefundRepository refundRepository,
            UserRepository userRepository,
            PaymentConverter paymentConverter,
            RefundConverter refundConverter) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.userRepository = userRepository;
        this.paymentConverter = paymentConverter;
        this.refundConverter = refundConverter;
    }

    @Override
    @Transactional
    public PaymentResponse createPayment(Long userId, PaymentRequest paymentRequest) {
        getUser(userId);
        Payment payment = paymentConverter.toEntity(paymentRequest);
        payment = paymentRepository.save(payment);
        return paymentConverter.toResponse(payment);
    }

    @Override
    public List<PaymentResponse> getPayments(Long userId) {
        getUser(userId);
        List<Payment> payments = paymentRepository.findByCheckoutUserId(userId);
        return payments.stream().map(paymentConverter::toResponse).toList();
    }

    @Override
    public PaymentResponse getPaymentById(Long userId, Long paymentId) {
        getUser(userId);
        Payment payment = paymentRepository.findByCheckoutUserIdAndId(userId, paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        return paymentConverter.toResponse(payment);
    }

    @Override
    public List<RefundResponse> getPaymentRefunds(Long userId, Long paymentId) {
        getUser(userId);
        paymentRepository.findByCheckoutUserIdAndId(userId, paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        List<Refund> refunds = refundRepository.findByPaymentCheckoutUserIdAndPaymentId(userId, paymentId);
        return refundConverter.toResponseList(refunds);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
