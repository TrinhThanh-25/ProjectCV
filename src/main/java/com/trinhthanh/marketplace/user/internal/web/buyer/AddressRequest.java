package com.trinhthanh.marketplace.user.internal.web.buyer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** Save an Address. {@code isDefault} true takes the Default address role over; it is ignored when editing. Each field is trimmed as it comes in, so it is validated and stored in that form. */
public record AddressRequest(
        @NotBlank @Size(max = 100) String recipientName,
        @NotNull @Pattern(regexp = "^0[0-9]{9}$") String phone,
        @NotNull @Size(min = 12, max = 255) String line,
        @Nullable Boolean isDefault) {

    public AddressRequest {
        recipientName = recipientName == null ? null : recipientName.strip();
        phone = phone == null ? null : phone.strip();
        line = line == null ? null : line.strip();
    }
}
