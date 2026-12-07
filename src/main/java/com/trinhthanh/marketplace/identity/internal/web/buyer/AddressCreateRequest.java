package com.trinhthanh.marketplace.identity.internal.web.buyer;

import com.trinhthanh.marketplace.identity.internal.service.address.AddressDetails;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Save an Address. {@code isDefault} true takes the Default address role over. Each field is trimmed as it comes in,
 * so it is validated and stored in that form.
 */
public record AddressCreateRequest(
        @NotBlank @Size(max = 100) String recipientName,
        @NotNull @Pattern(regexp = "^0[0-9]{9}$") String phone,
        @NotNull @Size(min = 12, max = 255) String line,
        @Nullable Boolean isDefault) {

    public AddressCreateRequest {
        recipientName = AddressFields.trim(recipientName);
        phone = AddressFields.trim(phone);
        line = AddressFields.trim(line);
    }

    AddressDetails details() {
        return new AddressDetails(recipientName, phone, line);
    }

    boolean makeDefault() {
        return Boolean.TRUE.equals(isDefault);
    }
}
