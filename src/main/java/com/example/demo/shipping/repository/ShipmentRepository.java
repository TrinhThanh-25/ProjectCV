package com.example.demo.shipping.repository;

import com.example.demo.shipping.entity.Shipment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {
    List<Shipment> findByOrderCheckoutUserIdAndOrderId(Long userId, Long orderId);

    List<Shipment> findByOrderCheckoutUserId(Long userId);

    Optional<Shipment> findByOrderCheckoutUserIdAndId(Long userId, Long shipmentId);
}
