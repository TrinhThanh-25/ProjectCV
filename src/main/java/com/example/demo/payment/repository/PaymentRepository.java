package com.example.demo.payment.repository;

import com.example.demo.payment.entity.Payment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByCheckoutUserId(Long userId);

    Optional<Payment> findByCheckoutUserIdAndId(Long userId, Long paymentId);
}
