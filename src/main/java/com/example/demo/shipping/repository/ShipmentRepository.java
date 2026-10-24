package com.example.demo.shipping.repository;

import com.example.demo.shipping.entity.Shipment;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {
    @EntityGraph(attributePaths = { "carrier", "trackingEvents", "order" })
    List<Shipment> findByOrderIdOrderByIdAsc(Long orderId);
}
