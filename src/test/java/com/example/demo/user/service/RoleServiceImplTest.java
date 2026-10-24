package com.example.demo.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.example.demo.user.converter.RoleConverter;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.entity.Role;
import com.example.demo.user.enums.RoleName;
import com.example.demo.user.exception.DefaultRoleNotFoundException;
import com.example.demo.user.repository.RoleRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RoleServiceImplTest {

    @Mock
    RoleRepository roleRepository;

    @Mock
    RoleConverter roleConverter;

    @InjectMocks
    RoleServiceImpl service;

    @Test
    void getUserRoles_shouldReturnRoleResponses() {
        List<Role> roles = List.of(new Role());
        when(roleRepository.findByUsersId(1L)).thenReturn(roles);
        List<RoleResponse> response = List.of(new RoleResponse());
        when(roleConverter.toResponseList(roles)).thenReturn(response);

        assertThat(service.getUserRoles(1L)).isSameAs(response);
    }

    @Test
    void getDefaultUserRoleEntity_shouldThrowConfigurationException_whenRoleIsMissing() {
        assertThrows(DefaultRoleNotFoundException.class, service::getDefaultUserRoleEntity);
    }

    @Test
    void getDefaultUserRoleEntity_shouldReturnExistingEntity() {
        Role role = new Role();
        when(roleRepository.findByRoleName(RoleName.USER)).thenReturn(Optional.of(role));

        assertThat(service.getDefaultUserRoleEntity()).isSameAs(role);
    }
}
