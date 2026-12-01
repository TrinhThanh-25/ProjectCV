package com.trinhthanh.marketplace.user.internal.web.buyer;

import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.security.CurrentUser;
import com.trinhthanh.marketplace.user.UserErrorCode;
import com.trinhthanh.marketplace.user.internal.service.AddressQueryService;
import com.trinhthanh.marketplace.user.internal.service.AddressService;
import com.trinhthanh.marketplace.user.internal.service.AddressView;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The caller's Addresses. Only the caller's own are ever reachable (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/me/addresses")
class AddressController {

    private final AddressService addresses;
    private final AddressQueryService queries;
    private final CurrentUser currentUser;

    AddressController(AddressService addresses, AddressQueryService queries, CurrentUser currentUser) {
        this.addresses = addresses;
        this.queries = queries;
        this.currentUser = currentUser;
    }

    @GetMapping
    List<AddressResponse> list() {
        return queries.list(currentUser.id()).stream()
                .map(AddressController::response)
                .toList();
    }

    @PostMapping
    ResponseEntity<AddressResponse> create(@Valid @RequestBody AddressRequest request) {
        AddressView created = addresses.create(
                currentUser.id(),
                request.recipientName(),
                request.phone(),
                request.line(),
                Boolean.TRUE.equals(request.isDefault()));
        return ResponseEntity.created(URI.create("/api/v1/me/addresses/" + created.id()))
                .body(response(created));
    }

    @GetMapping("/{id}")
    AddressResponse get(@PathVariable UUID id) {
        return queries.find(currentUser.id(), id)
                .map(AddressController::response)
                .orElseThrow(AddressController::notFound);
    }

    @PutMapping("/{id}")
    AddressResponse edit(@PathVariable UUID id, @Valid @RequestBody AddressRequest request) {
        return addresses
                .edit(currentUser.id(), id, request.recipientName(), request.phone(), request.line())
                .map(AddressController::response)
                .orElseThrow(AddressController::notFound);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable UUID id) {
        if (!addresses.delete(currentUser.id(), id)) {
            throw notFound();
        }
        return ResponseEntity.noContent().build();
    }

    @ApiResponse(responseCode = "204", description = "The Address is the Default address now, or already was")
    @PutMapping("/{id}/default")
    ResponseEntity<Void> makeDefault(@PathVariable UUID id) {
        if (!addresses.makeDefault(currentUser.id(), id)) {
            throw notFound();
        }
        return ResponseEntity.noContent().build();
    }

    /** Unknown and another User's Address are the same 404 (security.md#authorization). */
    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException(
                UserErrorCode.USER_ADDRESS_NOT_FOUND, UserErrorCode.USER_ADDRESS_NOT_FOUND.description());
    }

    private static AddressResponse response(AddressView view) {
        return new AddressResponse(view.id(), view.recipientName(), view.phone(), view.line(), view.isDefault());
    }
}
