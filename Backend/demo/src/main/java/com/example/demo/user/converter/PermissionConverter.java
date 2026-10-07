package com.example.demo.user.converter;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.demo.user.dto.response.PermissionResponse;
import com.example.demo.user.entity.Permission;

@Component
public class PermissionConverter {

    public PermissionResponse toResponse(Permission permission) {
        PermissionResponse response = new PermissionResponse();
        response.setId(permission.getId());
        response.setPermissionName(permission.getPermissionName());
        return response;
    }

    public List<PermissionResponse> toResponseList(List<Permission> permissions) {
        return permissions.stream().map(this::toResponse).toList();
    }
}
