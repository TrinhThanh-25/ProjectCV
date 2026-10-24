package com.example.demo.user.converter;

import static com.example.demo.testdata.user.AddressTestData.addressRequest;
import static com.example.demo.testdata.user.UserTestData.user;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.dto.response.AddressResponse;
import com.example.demo.user.entity.Address;
import com.example.demo.user.entity.User;
import java.util.List;
import org.junit.jupiter.api.Test;

class AddressConverterTest {

    private final AddressConverter converter = new AddressConverter();

    @Test
    void toEntity_shouldMapRequestFieldsWithoutAssigningIdentityOrOwner() {
        AddressRequest request = request();

        Address result = converter.toEntity(request);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                Address.builder()
                    .recipientName("Alice")
                    .recipientPhone("0901234567")
                    .addressText("123 Main Street")
                    .isDefault(true)
                    .build()
            );
    }

    @Test
    void toResponse_shouldMapAllAddressFieldsAndOwner() {
        Address address = Address.builder()
            .id(2L)
            .recipientName("Alice")
            .recipientPhone("0901234567")
            .addressText("123 Main Street")
            .isDefault(true)
            .user(user())
            .build();

        AddressResponse result = converter.toResponse(address);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                AddressResponse.builder()
                    .id(2L)
                    .recipientName("Alice")
                    .recipientPhone("0901234567")
                    .addressText("123 Main Street")
                    .isDefault(true)
                    .userId(1L)
                    .build()
            );
    }

    @Test
    void toResponseList_shouldMapFieldsInInputOrder() {
        Address first = Address.builder().id(2L).recipientName("Alice").isDefault(true).build();
        Address second = Address.builder().id(1L).recipientName("Bob").isDefault(false).build();

        List<AddressResponse> result = converter.toResponseList(List.of(first, second));

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(
                    AddressResponse.builder().id(2L).recipientName("Alice").isDefault(true).build(),
                    AddressResponse.builder().id(1L).recipientName("Bob").isDefault(false).build()
                )
            );
    }

    @Test
    void toResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toResponseList(List.of())).isEmpty();
    }

    @Test
    void updateEntity_shouldReplaceEditableFieldsAndPreserveIdentityAndOwner() {
        User owner = user();
        Address address = Address.builder()
            .id(2L)
            .user(owner)
            .recipientName("Old")
            .recipientPhone("0911111111")
            .addressText("Old address")
            .isDefault(false)
            .build();

        converter.updateEntity(request(), address);

        assertThat(address)
            .usingRecursiveComparison()
            .isEqualTo(
                Address.builder()
                    .id(2L)
                    .user(owner)
                    .recipientName("Alice")
                    .recipientPhone("0901234567")
                    .addressText("123 Main Street")
                    .isDefault(true)
                    .build()
            );
    }

    @Test
    void updateEntity_shouldPreserveDefaultFlag_whenRequestFlagIsNull() {
        Address address = Address.builder().isDefault(true).build();
        AddressRequest request = request();
        request.setIsDefault(null);

        converter.updateEntity(request, address);

        assertThat(address.getIsDefault()).isTrue();
    }

    private AddressRequest request() {
        AddressRequest request = addressRequest();
        request.setIsDefault(true);
        return request;
    }
}
