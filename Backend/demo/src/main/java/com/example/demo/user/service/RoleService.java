package com.example.demo.user.service;

import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.entity.Role;
import java.util.List;

public interface RoleService {
    List<RoleResponse> getUserRoles(Long userId);

    Role getDefaultUserRoleEntity();
}
