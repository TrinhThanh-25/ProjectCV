package com.example.demo.returnrequest.repository;

import com.example.demo.returnrequest.entity.ReturnRequest;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReturnRequestRepository extends JpaRepository<ReturnRequest, Long> {
    List<ReturnRequest> findByOrderCheckoutUserIdAndOrderId(Long userId, Long orderId);

    List<ReturnRequest> findByOrderCheckoutUserId(Long userId);

    Optional<ReturnRequest> findByOrderCheckoutUserIdAndId(Long userId, Long returnRequestId);
}
