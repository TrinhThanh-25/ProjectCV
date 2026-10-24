package com.example.demo.user.converter;

import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.dto.response.AddressResponse;
import com.example.demo.user.entity.Address;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class AddressConverter {

    public Address toEntity(AddressRequest addressRequest) {
        return Address.builder()
            .recipientName(addressRequest.getRecipientName())
            .recipientPhone(addressRequest.getRecipientPhone())
            .addressText(addressRequest.getAddressText())
            .isDefault(addressRequest.getIsDefault())
            .build();
    }

    public AddressResponse toResponse(Address address) {
        return AddressResponse.builder()
            .id(address.getId())
            .recipientName(address.getRecipientName())
            .recipientPhone(address.getRecipientPhone())
            .addressText(address.getAddressText())
            .isDefault(address.getIsDefault())
            .userId(address.getUser() == null ? null : address.getUser().getId())
            .build();
    }

    public List<AddressResponse> toResponseList(List<Address> addresses) {
        return addresses.stream().map(this::toResponse).toList();
    }

    public void updateEntity(AddressRequest addressRequest, Address address) {
        address.setRecipientName(addressRequest.getRecipientName());
        address.setRecipientPhone(addressRequest.getRecipientPhone());
        address.setAddressText(addressRequest.getAddressText());
        if (addressRequest.getIsDefault() != null) {
            address.setIsDefault(addressRequest.getIsDefault());
        }
    }
}
