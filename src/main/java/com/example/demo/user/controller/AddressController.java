package com.example.demo.user.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import com.example.demo.user.application.AddressCommandApplicationService;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.RequestHeader;
import com.example.demo.auth.util.JwtUtils;
import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.dto.response.AddressResponse;
import com.example.demo.user.service.AddressService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/addresses")
@PreAuthorize("hasAuthority('ADDRESS_MANAGE')")
public class AddressController {

    private final AddressService addressService;

    private final AddressCommandApplicationService addressCommands;

    public AddressController(AddressService addressService, AddressCommandApplicationService addressCommands) {
        this.addressCommands = addressCommands;
        this.addressService = addressService;
    }

    @Operation(parameters = @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER,
        required = true, description = "Reuse the same key for the same logical command; success-only replay",
        schema = @Schema(type = "string", minLength = 1, maxLength = 128, pattern = "[A-Za-z0-9._:-]{1,128}")))
    @ApiResponse(responseCode = "201", description = "Original committed success",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = AddressResponse.class)))
    @PostMapping
    public ResponseEntity<byte[]> createAddress(
        @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AddressRequest addressRequest,
        @RequestHeader HttpHeaders headers
    ) {
        return addressCommands.create(JwtUtils.getUserId(jwt), addressRequest, headers);
    }

    @GetMapping
    public ResponseEntity<List<AddressResponse>> getAddresses(@AuthenticationPrincipal Jwt jwt) {
        Long userId = JwtUtils.getUserId(jwt);
        List<AddressResponse> responses = addressService.getAddresses(userId);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{addressId}")
    public ResponseEntity<AddressResponse> getAddress(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long addressId
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        AddressResponse response = addressService.getAddress(userId, addressId);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{addressId}")
    public ResponseEntity<AddressResponse> updateAddress(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long addressId,
        @Valid @RequestBody AddressRequest addressRequest
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        AddressResponse response = addressService.updateAddress(userId, addressId, addressRequest);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{addressId}")
    public ResponseEntity<Void> deleteAddress(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long addressId
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        addressService.deleteAddress(userId, addressId);
        return ResponseEntity.noContent().build();
    }
}
