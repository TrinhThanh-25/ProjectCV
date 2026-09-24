package com.example.demo.payment.repository;

import com.example.demo.payment.entity.Refund;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefundRepository extends JpaRepository<Refund, Long> {
    List<Refund> findByOrderCheckoutUserIdAndOrderId(Long userId, Long orderId);

    List<Refund> findByPaymentCheckoutUserIdAndPaymentId(Long userId, Long paymentId);

    List<Refund> findByReturnRequestOrderCheckoutUserIdAndReturnRequestId(Long userId, Long returnRequestId);
}
