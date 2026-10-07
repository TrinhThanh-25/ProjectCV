package com.example.demo.user.dto.response;

import com.example.demo.user.enums.PermissionName;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PermissionResponse {
    private Long id;
    private PermissionName permissionName;
}
