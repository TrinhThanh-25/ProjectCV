package com.example.demo.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.IdempotencyControllerTestSupport;
import com.example.demo.idempotency.response.SnapshotSerializer;
import org.springframework.context.annotation.Import;
import com.example.demo.user.application.AddressCommandApplicationService;
import com.example.demo.testdata.user.AddressTestData;
import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.dto.response.AddressResponse;
import com.example.demo.user.service.AddressService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@Import({AddressCommandApplicationService.class, SnapshotSerializer.class})
@WebMvcTest(AddressController.class)
class AddressControllerTest extends IdempotencyControllerTestSupport {

    @MockitoBean
    AddressService addressService;

    @Test
    void createAddress_shouldReturnCreatedAndBindAddressRequest() throws Exception {
        AddressRequest request = addressRequest();
        AddressResponse response = new AddressResponse();
        response.setId(9L);
        response.setRecipientName("Alice");
        when(addressService.createAddress(eq(1L), any(AddressRequest.class))).thenReturn(response);
        mvc.perform(
            post("/api/me/addresses")
                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(9))
            .andExpect(jsonPath("$.recipientName").value("Alice"));
        ArgumentCaptor<AddressRequest> captor = ArgumentCaptor.forClass(AddressRequest.class);

        verify(addressService).createAddress(eq(1L), captor.capture());

        assertThat(captor.getValue().getRecipientName()).isEqualTo("Alice");
        assertThat(captor.getValue().getRecipientPhone()).isEqualTo("0901234567");
        assertThat(captor.getValue().getAddressText()).isEqualTo("HCM");
        assertThat(captor.getValue().getIsDefault()).isTrue();
    }

    @Test
    void createAddress_shouldReturnBadRequest_whenRequiredFieldsAreMissing() throws Exception {
        mvc.perform(
            post("/api/me/addresses")
                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(addressService);
    }

    @Test
    void getAddresses_shouldReturnOkWithOwnedAddressList() throws Exception {
        AddressResponse response = new AddressResponse();
        response.setId(9L);
        when(addressService.getAddresses(1L)).thenReturn(List.of(response));
        mvc.perform(get("/api/me/addresses"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(9));

        verify(addressService).getAddresses(1L);
    }

    @Test
    void getAddress_shouldReturnOkWithOwnedAddress() throws Exception {
        AddressResponse response = new AddressResponse();
        response.setId(9L);
        when(addressService.getAddress(1L, 9L)).thenReturn(response);
        mvc.perform(get("/api/me/addresses/9"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(9));
    }

    @Test
    void getAddress_shouldReturnNotFound_whenAddressDoesNotExist() throws Exception {
        when(addressService.getAddress(1L, 9L)).thenThrow(new ResourceNotFoundException("Address"));
        mvc.perform(get("/api/me/addresses/9"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Address"));
    }

    @Test
    void updateAddress_shouldReturnOkForAuthenticatedUser() throws Exception {
        AddressRequest request = addressRequest();
        AddressResponse response = new AddressResponse();
        response.setId(9L);
        when(addressService.updateAddress(eq(1L), eq(9L), any(AddressRequest.class))).thenReturn(
            response
        );
        mvc.perform(
            put("/api/me/addresses/9")
                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(9));
        ArgumentCaptor<AddressRequest> captor = ArgumentCaptor.forClass(AddressRequest.class);

        verify(addressService).updateAddress(eq(1L), eq(9L), captor.capture());

        assertThat(captor.getValue()).usingRecursiveComparison().isEqualTo(request);
    }

    @Test
    void createAddress_shouldReturnBadRequest_whenPhoneHasWrongFormat() throws Exception {
        AddressRequest request = addressRequest();
        request.setRecipientPhone("1234567890");

        mvc.perform(post("/api/me/addresses").with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(addressService);
    }

    @ParameterizedTest(name = "invalid recipient phone=[{0}] → HTTP 400")
    @NullAndEmptySource
    @ValueSource(strings = { " ", "090123456", "09012345678", "+84901234567", "090123456a", "0901234567\n" })
    void updateAddress_shouldRejectInvalidPhoneBeforeCallingService(String phone) throws Exception {
        AddressRequest request = addressRequest();
        request.setRecipientPhone(phone);

        mvc.perform(put("/api/me/addresses/9").with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(addressService);
    }

    @Test
    void deleteAddress_shouldReturnNoContent_whenAddressIsOwnedByUser() throws Exception {
        mvc.perform(delete("/api/me/addresses/9").with(csrf()).header("Idempotency-Key", "mvc-unit-command")).andExpect(status().isNoContent());

        verify(addressService).deleteAddress(1L, 9L);
    }

    private AddressRequest addressRequest() {
        AddressRequest request = AddressTestData.addressRequest();
        request.setAddressText("HCM");
        request.setIsDefault(true);
        return request;
    }
}
