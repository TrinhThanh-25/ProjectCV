package com.example.demo.shipping.repository;

import com.example.demo.shipping.entity.ShipmentItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipmentItemRepository extends JpaRepository<ShipmentItem, Long> {
    List<ShipmentItem> findByShipmentOrderCheckoutUserIdAndShipmentId(Long userId, Long shipmentId);
}
