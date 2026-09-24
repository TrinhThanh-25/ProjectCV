package com.example.demo.shipping.repository;

import com.example.demo.shipping.entity.ShipmentTrackingEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipmentTrackingEventRepository extends JpaRepository<ShipmentTrackingEvent, Long> {
    List<ShipmentTrackingEvent> findByShipmentIdOrderByOccurredAtDesc(Long shipmentId);
}
