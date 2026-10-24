package com.example.demo.user.controller;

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

    public AddressController(AddressService addressService) {
        this.addressService = addressService;
    }

    @PostMapping
    public ResponseEntity<AddressResponse> createAddress(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody AddressRequest addressRequest
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        AddressResponse response = addressService.createAddress(userId, addressRequest);
        return ResponseEntity.created(URI.create("/api/me/addresses/" + response.getId())).body(response);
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
