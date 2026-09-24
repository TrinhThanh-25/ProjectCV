package com.example.demo.shipping.repository;

import com.example.demo.shipping.entity.Carrier;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CarrierRepository extends JpaRepository<Carrier, Long> {
    Optional<Carrier> findByShipmentsOrderCheckoutUserIdAndShipmentsId(Long userId, Long shipmentId);
}
