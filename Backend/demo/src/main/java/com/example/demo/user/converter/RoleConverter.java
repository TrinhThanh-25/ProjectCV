package com.example.demo.user.converter;

import com.example.demo.user.dto.request.RoleRequest;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.entity.Role;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RoleConverter {

    public Role toEntity(RoleRequest roleRequest) {
        Role role = new Role();
        role.setRoleName(roleRequest.getRoleName());
        return role;
    }

    public RoleResponse toResponse(Role role) {
        RoleResponse roleResponse = new RoleResponse();
        roleResponse.setId(role.getId());
        roleResponse.setRoleName(role.getRoleName());
        return roleResponse;
    }

    public List<RoleResponse> toResponseList(List<Role> roles) {
        return roles.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            RoleRequest roleRequest,
            Role role
    ) {
        role.setRoleName(roleRequest.getRoleName());
    }
}
