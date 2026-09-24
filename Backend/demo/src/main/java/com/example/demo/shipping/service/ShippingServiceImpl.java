package com.example.demo.shipping.service;

import com.example.demo.shipping.converter.CarrierConverter;
import com.example.demo.shipping.converter.ShipmentConverter;
import com.example.demo.shipping.converter.ShipmentItemConverter;
import com.example.demo.shipping.converter.ShipmentTrackingEventConverter;
import com.example.demo.shipping.dto.response.CarrierResponse;
import com.example.demo.shipping.dto.response.ShipmentItemResponse;
import com.example.demo.shipping.dto.response.ShipmentResponse;
import com.example.demo.shipping.dto.response.ShipmentTrackingEventResponse;
import com.example.demo.shipping.entity.Carrier;
import com.example.demo.shipping.entity.Shipment;
import com.example.demo.shipping.entity.ShipmentItem;
import com.example.demo.shipping.entity.ShipmentTrackingEvent;
import com.example.demo.shipping.repository.CarrierRepository;
import com.example.demo.shipping.repository.ShipmentItemRepository;
import com.example.demo.shipping.repository.ShipmentRepository;
import com.example.demo.shipping.repository.ShipmentTrackingEventRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.order.repository.OrderRepository;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ShippingServiceImpl implements ShippingService {
    private final ShipmentRepository shipmentRepository;
    private final CarrierRepository carrierRepository;
    private final ShipmentItemRepository shipmentItemRepository;
    private final ShipmentTrackingEventRepository shipmentTrackingEventRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final ShipmentConverter shipmentConverter;
    private final CarrierConverter carrierConverter;
    private final ShipmentItemConverter shipmentItemConverter;
    private final ShipmentTrackingEventConverter shipmentTrackingEventConverter;

    public ShippingServiceImpl(
            ShipmentRepository shipmentRepository,
            CarrierRepository carrierRepository,
            ShipmentItemRepository shipmentItemRepository,
            ShipmentTrackingEventRepository shipmentTrackingEventRepository,
            UserRepository userRepository,
            OrderRepository orderRepository,
            ShipmentConverter shipmentConverter,
            CarrierConverter carrierConverter,
            ShipmentItemConverter shipmentItemConverter,
            ShipmentTrackingEventConverter shipmentTrackingEventConverter) {
        this.shipmentRepository = shipmentRepository;
        this.carrierRepository = carrierRepository;
        this.shipmentItemRepository = shipmentItemRepository;
        this.shipmentTrackingEventRepository = shipmentTrackingEventRepository;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.shipmentConverter = shipmentConverter;
        this.carrierConverter = carrierConverter;
        this.shipmentItemConverter = shipmentItemConverter;
        this.shipmentTrackingEventConverter = shipmentTrackingEventConverter;
    }

    @Override
    public List<ShipmentResponse> getOrderShipments(Long userId, Long orderId) {
        getUser(userId);
        orderRepository.findByCheckoutUserIdAndId(userId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        List<Shipment> shipments = shipmentRepository.findByOrderCheckoutUserIdAndOrderId(userId, orderId);
        return shipmentConverter.toResponseList(shipments);
    }

    @Override
    public List<ShipmentResponse> getShipments(Long userId) {
        getUser(userId);
        List<Shipment> shipments = shipmentRepository.findByOrderCheckoutUserId(userId);
        return shipmentConverter.toResponseList(shipments);
    }

    @Override
    public ShipmentResponse getShipmentById(Long userId, Long shipmentId) {
        getUser(userId);
        Shipment shipment = shipmentRepository.findByOrderCheckoutUserIdAndId(userId, shipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found"));
        return shipmentConverter.toResponse(shipment);
    }

    @Override
    public CarrierResponse getShipmentCarrier(Long userId, Long shipmentId) {
        getUser(userId);
        shipmentRepository.findByOrderCheckoutUserIdAndId(userId, shipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found"));
        Carrier carrier = carrierRepository.findByShipmentsOrderCheckoutUserIdAndShipmentsId(
                userId,
                shipmentId
        )
                .orElseThrow(() -> new ResourceNotFoundException("Carrier not found"));
        return carrierConverter.toResponse(carrier);
    }

    @Override
    public List<ShipmentItemResponse> getShipmentItems(Long userId, Long shipmentId) {
        getUser(userId);
        shipmentRepository.findByOrderCheckoutUserIdAndId(userId, shipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found"));
        List<ShipmentItem> shipmentItems =
                shipmentItemRepository.findByShipmentOrderCheckoutUserIdAndShipmentId(userId, shipmentId);
        return shipmentItemConverter.toResponseList(shipmentItems);
    }

    @Override
    public List<ShipmentTrackingEventResponse> getShipmentTrackingEvents(
            Long userId,
            Long shipmentId) {

        getUser(userId);
        shipmentRepository.findByOrderCheckoutUserIdAndId(userId, shipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found"));
        List<ShipmentTrackingEvent> events =
                shipmentTrackingEventRepository.findByShipmentIdOrderByOccurredAtDesc(shipmentId);
        return shipmentTrackingEventConverter.toResponseList(events);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
