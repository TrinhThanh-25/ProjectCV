package com.example.demo.user.service;

import static com.example.demo.testdata.user.AddressTestData.address;
import static com.example.demo.testdata.user.AddressTestData.addressRequest;
import static com.example.demo.testdata.user.AddressTestData.defaultAddress;
import static com.example.demo.testdata.user.UserTestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.common.exception.BusinessValidationException;
import com.example.demo.user.converter.AddressConverter;
import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.dto.response.AddressResponse;
import com.example.demo.user.entity.Address;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.AddressRepository;
import com.example.demo.user.service.impl.AddressServiceImpl;
import com.example.demo.user.validator.AddressValidator;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AddressServiceImplTest {

    @Mock
    AddressRepository addressRepository;

    @Mock
    UserService userService;

    @Mock
    AddressConverter addressConverter;

    private AddressServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AddressServiceImpl(addressRepository, userService, addressConverter, new AddressValidator());
    }

    @Test
    void createAddress_shouldClearPreviousDefault_whenNewAddressIsDefault() {
        User owner = user();
        Address old = defaultAddress();
        old.setId(10L);
        AddressRequest request = addressRequest();
        request.setIsDefault(true);
        Address created = defaultAddress();
        AddressResponse response = new AddressResponse();
        when(userService.getUserEntityForUpdate(1L)).thenReturn(owner);
        when(addressRepository.findByUserIdAndIsDefaultTrue(1L)).thenReturn(List.of(old));
        when(addressConverter.toEntity(request)).thenReturn(created);
        when(addressRepository.save(created)).thenReturn(created);
        when(addressConverter.toResponse(created)).thenReturn(response);

        assertThat(service.createAddress(1L, request)).isSameAs(response);
        assertThat(old.getIsDefault()).isFalse();
        assertThat(created.getUser()).isSameAs(owner);

        verify(addressRepository).flush();
    }

    @Test
    void createAddress_shouldPreserveDefaults_whenNewAddressIsNotDefault() {
        AddressRequest request = addressRequest();
        Address created = address();
        when(userService.getUserEntityForUpdate(1L)).thenReturn(user());
        when(addressRepository.existsByUserId(1L)).thenReturn(true);
        when(addressConverter.toEntity(request)).thenReturn(created);
        service.createAddress(1L, request);

        assertThat(created.getIsDefault()).isFalse();
        verify(addressRepository, never()).flush();
    }

    @ParameterizedTest(name = "first address requested default={0} → default")
    @NullSource
    @ValueSource(booleans = false)
    void createAddress_shouldMakeFirstAddressDefault_whenDefaultIsNotRequested(Boolean makeDefault) {
        AddressRequest request = addressRequest();
        request.setIsDefault(makeDefault);
        Address created = address();
        when(userService.getUserEntityForUpdate(1L)).thenReturn(user());
        when(addressConverter.toEntity(request)).thenReturn(created);

        service.createAddress(1L, request);

        assertThat(created.getIsDefault()).isTrue();
        verify(addressRepository).save(created);
    }

    @Test
    void createAddress_shouldRejectCreation_whenUserDoesNotExist() {
        when(userService.getUserEntityForUpdate(1L)).thenThrow(new ResourceNotFoundException("User"));

        assertThrows(ResourceNotFoundException.class, () ->
            service.createAddress(1L, addressRequest())
        );

        verifyNoInteractions(addressRepository, addressConverter);
    }

    @Test
    void getAddresses_shouldReturnOnlyUsersAddresses() {
        List<Address> addresses = List.of(address());
        when(addressRepository.findByUserId(1L)).thenReturn(addresses);
        List<AddressResponse> responses = List.of(new AddressResponse());
        when(addressConverter.toResponseList(addresses)).thenReturn(responses);

        assertThat(service.getAddresses(1L)).isSameAs(responses);

        verify(userService).getUserEntity(1L);
    }

    @Test
    void getAddress_shouldReturnOwnedAddress() {
        Address address = address();
        when(addressRepository.findByUserIdAndId(1L, 2L)).thenReturn(Optional.of(address));
        AddressResponse response = new AddressResponse();
        when(addressConverter.toResponse(address)).thenReturn(response);

        assertThat(service.getAddress(1L, 2L)).isSameAs(response);
    }

    @Test
    void updateAddress_shouldMaintainSingleDefaultAndPreserveCurrentDefault() {
        Address current = defaultAddress();
        Address other = defaultAddress();
        other.setId(3L);
        when(addressRepository.findByUserIdAndId(1L, 2L)).thenReturn(Optional.of(current));
        when(addressRepository.findByUserIdAndIsDefaultTrue(1L)).thenReturn(
            List.of(current, other)
        );
        when(addressRepository.save(current)).thenReturn(current);
        AddressRequest request = addressRequest();
        request.setIsDefault(true);
        service.updateAddress(1L, 2L, request);

        assertThat(current.getIsDefault()).isTrue();
        assertThat(other.getIsDefault()).isFalse();

        verify(addressConverter).updateEntity(request, current);
        verify(addressRepository).save(current);
    }

    @Test
    void updateAddress_shouldRejectUnsettingCurrentDefault() {
        Address current = defaultAddress();
        AddressRequest request = addressRequest();
        request.setIsDefault(false);
        when(addressRepository.findByUserIdAndId(1L, 2L)).thenReturn(Optional.of(current));

        assertThrows(BusinessValidationException.class, () -> service.updateAddress(1L, 2L, request));

        assertThat(current.getIsDefault()).isTrue();
        verifyNoInteractions(addressConverter);
        verify(addressRepository, never()).save(any());
    }

    @Test
    void deleteAddress_shouldDeleteOwnedAddress() {
        Address address = address();
        when(addressRepository.findByUserIdAndId(1L, 2L)).thenReturn(Optional.of(address));
        service.deleteAddress(1L, 2L);

        verify(addressRepository).delete(address);
    }

    @Test
    void deleteAddress_shouldPromoteNewestRemainingAddress_whenDeletingDefault() {
        Address current = defaultAddress();
        Address replacement = address();
        replacement.setId(8L);
        when(addressRepository.findByUserIdAndId(1L, 2L)).thenReturn(Optional.of(current));
        when(addressRepository.findFirstByUserIdAndIdNotOrderByIdDesc(1L, 2L))
            .thenReturn(Optional.of(replacement));

        service.deleteAddress(1L, 2L);

        assertThat(replacement.getIsDefault()).isTrue();
        verify(addressRepository).delete(current);
    }

    @Test
    void deleteAddress_shouldAllowEmptyAddressBook_whenDeletingLastDefault() {
        Address current = defaultAddress();
        when(addressRepository.findByUserIdAndId(1L, 2L)).thenReturn(Optional.of(current));

        service.deleteAddress(1L, 2L);

        verify(addressRepository).delete(current);
    }

    @Test
    void deleteAddress_shouldRejectMissingAddressWithoutDeleting() {
        assertThrows(ResourceNotFoundException.class, () -> service.deleteAddress(1L, 99L));

        verify(addressRepository, never()).delete(any());
    }

    @Test
    void getAddressEntity_shouldReturnOwnedEntity() {
        Address address = address();
        when(addressRepository.findByUserIdAndId(1L, 2L)).thenReturn(Optional.of(address));

        assertThat(service.getAddressEntity(1L, 2L)).isSameAs(address);
    }

    @Test
    void getAddressEntity_shouldRejectMissingAddress() {
        assertThrows(ResourceNotFoundException.class, () -> service.getAddressEntity(1L, 99L));
    }
}
