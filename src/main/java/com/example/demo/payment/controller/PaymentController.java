package com.example.demo.payment.controller;

import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.dto.response.RefundResponse;
import com.example.demo.payment.service.PaymentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/payments")
public class PaymentController {
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @Valid @RequestBody PaymentRequest paymentRequest) {
        Long userId = null;
        PaymentResponse paymentResponse = paymentService.createPayment(userId, paymentRequest);
        return ResponseEntity.ok(paymentResponse);
    }

    @GetMapping
    public ResponseEntity<List<PaymentResponse>> getPayments() {
        Long userId = null;
        List<PaymentResponse> paymentResponses = paymentService.getPayments(userId);
        return ResponseEntity.ok(paymentResponses);
    }

    @GetMapping("/{paymentId}")
    public ResponseEntity<PaymentResponse> getPaymentById(
            @PathVariable Long paymentId) {
        Long userId = null;
        PaymentResponse paymentResponse = paymentService.getPaymentById(userId, paymentId);
        return ResponseEntity.ok(paymentResponse);
    }

    @GetMapping("/{paymentId}/refunds")
    public ResponseEntity<List<RefundResponse>> getPaymentRefunds(
            @PathVariable Long paymentId) {
        Long userId = null;
        List<RefundResponse> refundResponses = paymentService.getPaymentRefunds(userId, paymentId);
        return ResponseEntity.ok(refundResponses);
    }

}
