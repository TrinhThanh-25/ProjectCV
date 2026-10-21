package com.example.demo.user.converter;

import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.entity.Role;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RoleConverter {

    private final PermissionConverter permissionConverter;

    public RoleConverter(PermissionConverter permissionConverter) {
        this.permissionConverter = permissionConverter;
    }

    public RoleResponse toResponse(Role role) {
        RoleResponse roleResponse = new RoleResponse();
        roleResponse.setId(role.getId());
        roleResponse.setRoleName(role.getRoleName());
        roleResponse.setPermissions(
            role.getPermissions() == null
                ? List.of()
                : permissionConverter.toResponseList(role.getPermissions())
        );
        return roleResponse;
    }

    public List<RoleResponse> toResponseList(List<Role> roles) {
        return roles.stream().map(this::toResponse).toList();
    }
}
