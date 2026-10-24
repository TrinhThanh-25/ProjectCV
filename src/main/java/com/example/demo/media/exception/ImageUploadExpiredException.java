package com.example.demo.media.exception;

import com.example.demo.common.exception.BusinessConflictException;

public class ImageUploadExpiredException extends BusinessConflictException {

    public ImageUploadExpiredException() {
        super("Image upload has expired; create a new upload");
    }
}
