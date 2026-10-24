package com.example.demo.testdata.user;

import static com.example.demo.testdata.user.UserTestData.activeUser;

import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.entity.Address;

public final class AddressTestData {

    private AddressTestData() {}

    public static Address address() {
        return Address.builder()
            .id(2L)
            .recipientName("Alice")
            .recipientPhone("0901234567")
            .addressText("123 Main Street")
            .isDefault(false)
            .user(activeUser())
            .build();
    }

    public static Address defaultAddress() {
        Address address = address();
        address.setIsDefault(true);
        return address;
    }

    public static AddressRequest addressRequest() {
        AddressRequest request = new AddressRequest();
        request.setRecipientName("Alice");
        request.setRecipientPhone("0901234567");
        request.setAddressText("123 Main Street");
        request.setIsDefault(false);
        return request;
    }
}
