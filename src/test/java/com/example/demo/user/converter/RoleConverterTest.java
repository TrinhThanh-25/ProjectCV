package com.example.demo.user.converter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.example.demo.user.dto.response.PermissionResponse;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.entity.Permission;
import com.example.demo.user.entity.Role;
import com.example.demo.user.enums.PermissionName;
import com.example.demo.user.enums.RoleName;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RoleConverterTest {

    @Mock
    private PermissionConverter permissionConverter;

    @InjectMocks
    private RoleConverter converter;

    @Test
    void toResponse_shouldMapIdentityNameAndConvertedPermissions() {
        Role role = role(2L, RoleName.USER);
        Permission permission = new Permission();
        permission.setId(3L);
        role.setPermissions(List.of(permission));
        PermissionResponse permissionResponse = new PermissionResponse();
        permissionResponse.setId(3L);
        permissionResponse.setPermissionName(PermissionName.PROFILE_MANAGE);
        List<PermissionResponse> permissions = List.of(permissionResponse);
        when(permissionConverter.toResponseList(role.getPermissions())).thenReturn(permissions);

        RoleResponse result = converter.toResponse(role);

        assertThat(result.getId()).isEqualTo(2L);
        assertThat(result.getRoleName()).isEqualTo(RoleName.USER);
        assertThat(result.getPermissions()).isSameAs(permissions);
    }

    @Test
    void toResponse_shouldReturnEmptyPermissions_whenPermissionsAreAbsent() {
        RoleResponse result = converter.toResponse(role(2L, RoleName.USER));

        assertThat(result.getId()).isEqualTo(2L);
        assertThat(result.getRoleName()).isEqualTo(RoleName.USER);
        assertThat(result.getPermissions()).isEmpty();
    }

    @Test
    void toResponseList_shouldMapRolesInInputOrder() {
        List<RoleResponse> result = converter.toResponseList(
            List.of(role(2L, RoleName.ADMIN), role(1L, RoleName.USER))
        );

        assertThat(result).extracting("id").containsExactly(2L, 1L);
        assertThat(result).extracting("roleName").containsExactly(RoleName.ADMIN, RoleName.USER);
        assertThat(result).allSatisfy(response -> assertThat(response.getPermissions()).isEmpty());
    }

    @Test
    void toResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toResponseList(List.of())).isEmpty();
    }

    private Role role(Long id, RoleName name) {
        Role role = new Role();
        role.setId(id);
        role.setRoleName(name);
        return role;
    }
}
