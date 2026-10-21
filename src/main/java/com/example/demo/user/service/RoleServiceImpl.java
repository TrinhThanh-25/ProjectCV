package com.example.demo.user.service;

import com.example.demo.user.converter.RoleConverter;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.entity.Role;
import com.example.demo.user.enums.RoleName;
import com.example.demo.user.exception.DefaultRoleNotFoundException;
import com.example.demo.user.repository.RoleRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;
    private final RoleConverter roleConverter;

    @Override
    @Transactional(readOnly = true)
    public List<RoleResponse> getUserRoles(Long userId) {
        List<Role> roles = roleRepository.findByUsersId(userId);
        return roleConverter.toResponseList(roles);
    }

    @Override
    @Transactional(readOnly = true)
    public Role getDefaultUserRoleEntity() {
        return roleRepository
            .findByRoleName(RoleName.USER)
            .orElseThrow(() -> new DefaultRoleNotFoundException("Default USER role not found"));
    }
}
