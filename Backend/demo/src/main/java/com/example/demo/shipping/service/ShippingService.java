package com.example.demo.shipping.service;

import com.example.demo.shipping.dto.response.ShipmentResponse;
import java.util.List;

public interface ShippingService {

    List<ShipmentResponse> getShipmentsForOrder(Long orderId);
}
