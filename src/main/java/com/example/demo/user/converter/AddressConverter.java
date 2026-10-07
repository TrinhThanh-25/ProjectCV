package com.example.demo.user.converter;

import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.dto.response.AddressResponse;
import com.example.demo.user.entity.Address;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class AddressConverter {

    public Address toEntity(AddressRequest addressRequest) {
        Address address = new Address();
        address.setRecipientName(addressRequest.getRecipientName());
        address.setRecipientPhone(addressRequest.getRecipientPhone());
        address.setAddressText(addressRequest.getAddressText());
        address.setIsDefault(addressRequest.getIsDefault());
        return address;
    }

    public AddressResponse toResponse(Address address) {
        AddressResponse addressResponse = new AddressResponse();
        addressResponse.setId(address.getId());
        addressResponse.setRecipientName(address.getRecipientName());
        addressResponse.setRecipientPhone(address.getRecipientPhone());
        addressResponse.setAddressText(address.getAddressText());
        addressResponse.setIsDefault(address.getIsDefault());
        addressResponse.setUserId(address.getUser() == null ? null : address.getUser().getId());
        return addressResponse;
    }

    public List<AddressResponse> toResponseList(List<Address> addresses) {
        return addresses.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            AddressRequest addressRequest,
            Address address
    ) {
        address.setRecipientName(addressRequest.getRecipientName());
        address.setRecipientPhone(addressRequest.getRecipientPhone());
        address.setAddressText(addressRequest.getAddressText());
        address.setIsDefault(addressRequest.getIsDefault());
    }
}
