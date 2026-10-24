package com.example.demo.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.user.dto.request.AddressRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AddressServiceIT extends ServiceIntegrationSupport {

    private UserFixtures users;

    @Autowired
    AddressService service;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
    }

    @Test
    void createAddress_shouldMakeNewAddressTheOnlyDefault() {
        Long user = users.user();
        Long first = service.createAddress(user, request(true)).getId();
        Long second = service.createAddress(user, request(true)).getId();

        assertThat(service.getAddress(user, first).getIsDefault()).isFalse();
        assertThat(service.getAddress(user, second).getIsDefault()).isTrue();
    }

    @Test
    void getAddress_shouldRejectForeignAddress() {
        Long owner = users.user();
        Long other = users.user();
        Long address = users.address(owner, true);

        assertThrows(ResourceNotFoundException.class, () -> service.getAddress(other, address));
        assertThat(service.getAddress(owner, address).getUserId()).isEqualTo(owner);
    }

    @Test
    void updateAddress_shouldMakeUpdatedAddressTheOnlyDefault() {
        Long user = users.user();
        Long first = service.createAddress(user, request(true)).getId();
        Long second = service.createAddress(user, request(true)).getId();
        service.updateAddress(user, first, request(true));

        assertThat(service.getAddress(user, first).getIsDefault()).isTrue();
        assertThat(service.getAddress(user, second).getIsDefault()).isFalse();
        assertThat(service.getAddresses(user).size()).isEqualTo(2);
    }

    @Test
    void updateAddress_shouldRejectForeignAddress() {
        Long owner = users.user();
        Long other = users.user();
        Long address = users.address(owner, true);

        assertThrows(ResourceNotFoundException.class, () ->
            service.updateAddress(other, address, request(false))
        );
        assertThat(service.getAddress(owner, address).getUserId()).isEqualTo(owner);
    }

    @Test
    void deleteAddress_shouldRejectForeignAddress() {
        Long owner = users.user();
        Long other = users.user();
        Long address = users.address(owner, true);

        assertThrows(ResourceNotFoundException.class, () -> service.deleteAddress(other, address));
        assertThat(service.getAddress(owner, address).getUserId()).isEqualTo(owner);
    }

    @Test
    void deleteAddress_shouldRemoveOnlyRequestedAddress() {
        Long user = users.user();
        Long address = users.address(user, false);
        service.deleteAddress(user, address);

        assertThat(service.getAddresses(user).isEmpty()).isTrue();
    }

    private AddressRequest request(boolean primary) {
        AddressRequest request = new AddressRequest();
        request.setRecipientName("Alice");
        request.setRecipientPhone("0901234567");
        request.setAddressText("123 Test Street");
        request.setIsDefault(primary);
        return request;
    }
}
