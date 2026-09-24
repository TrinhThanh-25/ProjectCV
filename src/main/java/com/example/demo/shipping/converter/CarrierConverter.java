package com.example.demo.shipping.converter;

import com.example.demo.shipping.dto.request.CarrierRequest;
import com.example.demo.shipping.dto.response.CarrierResponse;
import com.example.demo.shipping.entity.Carrier;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CarrierConverter {

    public Carrier toEntity(CarrierRequest carrierRequest) {
        Carrier carrier = new Carrier();
        carrier.setCarrierName(carrierRequest.getCarrierName());
        return carrier;
    }

    public CarrierResponse toResponse(Carrier carrier) {
        CarrierResponse carrierResponse = new CarrierResponse();
        carrierResponse.setId(carrier.getId());
        carrierResponse.setCarrierName(carrier.getCarrierName());
        return carrierResponse;
    }

    public List<CarrierResponse> toResponseList(List<Carrier> entities) {
        return entities.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            CarrierRequest carrierRequest,
            Carrier carrier
    ) {
        carrier.setCarrierName(carrierRequest.getCarrierName());
    }
}
