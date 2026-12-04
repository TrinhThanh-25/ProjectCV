package com.trinhthanh.marketplace.user.internal.web.buyer;

import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.id.AddressId;
import com.trinhthanh.marketplace.shared.security.CurrentUser;
import com.trinhthanh.marketplace.user.UserErrorCode;
import com.trinhthanh.marketplace.user.internal.mapper.AddressMapper;
import com.trinhthanh.marketplace.user.internal.mapper.AddressView;
import com.trinhthanh.marketplace.user.internal.service.AddressQueryService;
import com.trinhthanh.marketplace.user.internal.service.AddressService;
import io.swagger.v3.oas.annotations.media.Content;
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
    private final AddressMapper mapper;
    private final CurrentUser currentUser;

    AddressController(
            AddressService addresses, AddressQueryService queries, AddressMapper mapper, CurrentUser currentUser) {
        this.addresses = addresses;
        this.queries = queries;
        this.mapper = mapper;
        this.currentUser = currentUser;
    }

    @ApiResponse(responseCode = "200", description = "The caller's Addresses, the Default address first")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping
    List<AddressResponse> list() {
        return queries.list(currentUser.id()).stream().map(mapper::toResponse).toList();
    }

    @ApiResponse(responseCode = "201", description = "The saved Address; Location names it")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "409", description = "USER_ADDRESS_DEFAULT_CONFLICT", content = @Content)
    @ApiResponse(responseCode = "422", description = "USER_ADDRESS_LIMIT_REACHED", content = @Content)
    @PostMapping
    ResponseEntity<AddressResponse> create(@Valid @RequestBody AddressCreateRequest request) {
        AddressView created = addresses.create(currentUser.id(), request.details(), request.makeDefault());
        return ResponseEntity.created(URI.create("/api/v1/me/addresses/" + created.id()))
                .body(mapper.toResponse(created));
    }

    @ApiResponse(responseCode = "200", description = "The Address")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "404", description = "USER_ADDRESS_NOT_FOUND", content = @Content)
    @GetMapping("/{id}")
    AddressResponse get(@PathVariable UUID id) {
        return queries.find(currentUser.id(), new AddressId(id))
                .map(mapper::toResponse)
                .orElseThrow(AddressController::notFound);
    }

    @ApiResponse(responseCode = "200", description = "The edited Address")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "404", description = "USER_ADDRESS_NOT_FOUND", content = @Content)
    @PutMapping("/{id}")
    AddressResponse edit(@PathVariable UUID id, @Valid @RequestBody AddressEditRequest request) {
        return addresses
                .edit(currentUser.id(), new AddressId(id), request.details())
                .map(mapper::toResponse)
                .orElseThrow(AddressController::notFound);
    }

    @ApiResponse(responseCode = "204", description = "Deleted; a deleted default passes to the newest remaining one")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "404", description = "USER_ADDRESS_NOT_FOUND", content = @Content)
    @ApiResponse(responseCode = "409", description = "USER_ADDRESS_DEFAULT_CONFLICT", content = @Content)
    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable UUID id) {
        if (!addresses.delete(currentUser.id(), new AddressId(id))) {
            throw notFound();
        }
        return ResponseEntity.noContent().build();
    }

    @ApiResponse(responseCode = "204", description = "The Address is the Default address now, or already was")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "404", description = "USER_ADDRESS_NOT_FOUND", content = @Content)
    @ApiResponse(responseCode = "409", description = "USER_ADDRESS_DEFAULT_CONFLICT", content = @Content)
    @PostMapping("/{id}/make-default")
    ResponseEntity<Void> makeDefault(@PathVariable UUID id) {
        if (!addresses.makeDefault(currentUser.id(), new AddressId(id))) {
            throw notFound();
        }
        return ResponseEntity.noContent().build();
    }

    /** Unknown and another User's Address are the same 404 (security.md#authorization). */
    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException(
                UserErrorCode.USER_ADDRESS_NOT_FOUND, UserErrorCode.USER_ADDRESS_NOT_FOUND.description());
    }
}
