package com.example.demo.promotion.exception;

import com.example.demo.common.exception.DataConsistencyException;

/** A persisted voucher has an invalid discount configuration. */
public class InvalidVoucherConfigurationException extends DataConsistencyException {

    public InvalidVoucherConfigurationException(String message) {
        super(message);
    }

    public InvalidVoucherConfigurationException(String message, Throwable cause) {
        super(message, cause);
    }
}
