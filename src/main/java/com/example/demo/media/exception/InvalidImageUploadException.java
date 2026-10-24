package com.example.demo.media.exception;

import com.example.demo.common.exception.BusinessValidationException;

public class InvalidImageUploadException extends BusinessValidationException {

    public InvalidImageUploadException(String message) {
        super(message);
    }

    public InvalidImageUploadException(String message, Throwable cause) {
        super(message, cause);
    }
}
