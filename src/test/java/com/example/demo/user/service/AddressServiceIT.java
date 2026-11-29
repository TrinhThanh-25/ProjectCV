package com.example.demo.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static com.example.demo.testdata.user.AddressTestData.addressRequest;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.common.exception.BusinessValidationException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.user.dto.request.AddressRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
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
        UserFixtures.AddressOwnership ownership = users.addressWithOtherUser();

        assertThrows(ResourceNotFoundException.class, () ->
            service.getAddress(ownership.otherUserId(), ownership.addressId())
        );
        assertThat(service.getAddress(ownership.ownerId(), ownership.addressId()).getUserId())
            .isEqualTo(ownership.ownerId());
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
        UserFixtures.AddressOwnership ownership = users.addressWithOtherUser();

        assertThrows(ResourceNotFoundException.class, () ->
            service.updateAddress(ownership.otherUserId(), ownership.addressId(), request(false))
        );
        assertThat(service.getAddress(ownership.ownerId(), ownership.addressId()).getUserId())
            .isEqualTo(ownership.ownerId());
    }

    @Test
    void deleteAddress_shouldRejectForeignAddress() {
        UserFixtures.AddressOwnership ownership = users.addressWithOtherUser();

        assertThrows(ResourceNotFoundException.class, () ->
            service.deleteAddress(ownership.otherUserId(), ownership.addressId())
        );
        assertThat(service.getAddress(ownership.ownerId(), ownership.addressId()).getUserId())
            .isEqualTo(ownership.ownerId());
    }

    @Test
    void deleteAddress_shouldPromoteHighestIdAmongRemainingAddresses() {
        Long userId = users.user();
        Long original = service.createAddress(userId, request(true)).getId();
        Long older = service.createAddress(userId, request(false)).getId();
        Long newest = service.createAddress(userId, request(false)).getId();

        service.deleteAddress(userId, original);

        assertThat(service.getAddress(userId, newest).getIsDefault()).isTrue();
        assertThat(service.getAddress(userId, older).getIsDefault()).isFalse();
        assertThat(jdbc.queryForObject(
            "SELECT COUNT(*) FROM addresses WHERE user_id=? AND is_default", Long.class, userId
        )).isEqualTo(1L);
    }

    @Test
    void updateAddress_shouldRollbackChanges_whenUnsettingDefault() {
        Long userId = users.user();
        Long addressId = service.createAddress(userId, request(true)).getId();
        AddressRequest update = request(false);
        update.setRecipientName("Rejected change");

        assertThrows(BusinessValidationException.class, () -> service.updateAddress(userId, addressId, update));

        assertThat(service.getAddress(userId, addressId).getIsDefault()).isTrue();
        assertThat(service.getAddress(userId, addressId).getRecipientName()).isEqualTo("Alice");
    }

    @ParameterizedTest(name = "first address default flag={0} → default")
    @NullSource
    @ValueSource(booleans = false)
    void createAddress_shouldPersistFirstAddressAsDefault_whenDefaultIsNotRequested(Boolean flag) {
        Long userId = users.user();
        AddressRequest create = request(false);
        create.setIsDefault(flag);

        Long addressId = service.createAddress(userId, create).getId();

        assertThat(service.getAddress(userId, addressId).getIsDefault()).isTrue();
    }

    @Test
    void deleteAddress_shouldRemoveOnlyRequestedAddress() {
        Long user = users.user();
        Long address = users.address(user, false);
        service.deleteAddress(user, address);

        assertThat(service.getAddresses(user).isEmpty()).isTrue();
    }

    private AddressRequest request(boolean primary) {
        AddressRequest request = addressRequest();
        request.setAddressText("123 Test Street");
        request.setIsDefault(primary);
        return request;
    }
}
