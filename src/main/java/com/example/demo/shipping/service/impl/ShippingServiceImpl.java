package com.example.demo.shipping.service.impl;

import com.example.demo.shipping.converter.ShipmentConverter;
import com.example.demo.shipping.dto.response.ShipmentResponse;
import com.example.demo.shipping.entity.Shipment;
import com.example.demo.shipping.repository.ShipmentRepository;
import com.example.demo.shipping.service.ShippingService;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShippingServiceImpl implements ShippingService {

    private final ShipmentRepository shipmentRepository;
    private final ShipmentConverter shipmentConverter;

    public ShippingServiceImpl(
        ShipmentRepository shipmentRepository,
        ShipmentConverter shipmentConverter
    ) {
        this.shipmentRepository = shipmentRepository;
        this.shipmentConverter = shipmentConverter;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShipmentResponse> getShipmentsForOrder(Long orderId) {
        List<Shipment> shipments = shipmentRepository.findByOrderIdOrderByIdAsc(orderId);
        return shipmentConverter.toResponseList(shipments);
    }
}
