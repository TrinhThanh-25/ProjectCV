package com.trinhthanh.marketplace.media.internal.web.buyer.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Ask for an upload slot. Both values are signed into the PUT, so storage refuses any other type or length.
 *
 * @param contentType {@code image/jpeg}, {@code image/png} or {@code image/webp}
 * @param sizeBytes the exact size of the file, 1 to 5,242,880 (a Long, so a larger number is a validation error, not a parse error)
 */
public record UploadSlotRequest(
        @NotNull @Pattern(regexp = "image/(jpeg|png|webp)") String contentType,
        @NotNull @Min(1) @Max(5_242_880) Long sizeBytes) {}
