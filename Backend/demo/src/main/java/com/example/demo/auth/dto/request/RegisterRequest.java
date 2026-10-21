package com.example.demo.auth.dto.request;

import jakarta.validation.constraints.Size;

public class RegisterRequest extends LoginRequest {

    @Override
    @Size(min = 3, max = 255)
    public String getUsername() {
        return super.getUsername();
    }

    @Override
    @Size(min = 8, max = 72)
    public String getPassword() {
        return super.getPassword();
    }
}
