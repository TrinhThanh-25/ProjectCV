package com.trinhthanh.marketplace.identity.internal.service.address;

/**
 * The three fields a User types for an Address, already trimmed and validated. Personal data: never log it.
 */
public record AddressDetails(String recipientName, String phone, String line) {

    @Override
    public String toString() {
        return "AddressDetails[redacted]";
    }
}
