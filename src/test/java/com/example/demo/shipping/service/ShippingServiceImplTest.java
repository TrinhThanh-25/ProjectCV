package com.example.demo.shipping.service;

import static com.example.demo.testdata.shipping.ShippingTestData.pendingShipment;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.example.demo.shipping.converter.ShipmentConverter;
import com.example.demo.shipping.dto.response.ShipmentResponse;
import com.example.demo.shipping.entity.Shipment;
import com.example.demo.shipping.repository.ShipmentRepository;
import com.example.demo.shipping.service.impl.ShippingServiceImpl;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ShippingServiceImplTest {

    @Mock
    ShipmentRepository shipmentRepository;

    @Mock
    ShipmentConverter shipmentConverter;

    @InjectMocks
    ShippingServiceImpl service;

    @Test
    void getShipmentsForOrder_shouldReturnOrderedShipmentResponses() {
        List<Shipment> entities = List.of(pendingShipment());
        List<ShipmentResponse> responses = List.of(new ShipmentResponse());
        when(shipmentRepository.findByOrderIdOrderByIdAsc(6L)).thenReturn(entities);
        when(shipmentConverter.toResponseList(entities)).thenReturn(responses);

        assertThat(service.getShipmentsForOrder(6L)).isSameAs(responses);
    }

    @Test
    void getShipmentsForOrder_shouldReturnEmptyList_whenNoShipmentsExist() {
        when(shipmentConverter.toResponseList(List.of())).thenReturn(List.of());

        assertThat(service.getShipmentsForOrder(6L)).isEmpty();
    }
}
