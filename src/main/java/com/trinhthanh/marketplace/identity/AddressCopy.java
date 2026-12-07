package com.trinhthanh.marketplace.identity;

/** The fields of an Address that an Order keeps. Personal data: never log it. */
public record AddressCopy(String recipientName, String phone, String line) {

    @Override
    public String toString() {
        return "AddressCopy[redacted]";
    }
}
