package com.example.demo.user.converter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.example.demo.user.dto.response.PermissionResponse;
import com.example.demo.user.entity.Permission;
import com.example.demo.user.enums.PermissionName;
import java.util.List;
import org.junit.jupiter.api.Test;

class PermissionConverterTest {

    private final PermissionConverter converter = new PermissionConverter();

    @Test
    void toResponseList_shouldMapAllPermissionsInInputOrder() {
        List<PermissionResponse> result = converter.toResponseList(
            List.of(
                permission(2L, PermissionName.PROFILE_MANAGE),
                permission(1L, PermissionName.CART_MANAGE)
            )
        );

        assertThat(result)
            .extracting("id", "permissionName")
            .containsExactly(
                tuple(2L, PermissionName.PROFILE_MANAGE),
                tuple(1L, PermissionName.CART_MANAGE)
            );
    }

    @Test
    void toResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toResponseList(List.of())).isEmpty();
    }

    private Permission permission(Long id, PermissionName name) {
        Permission permission = new Permission();
        permission.setId(id);
        permission.setPermissionName(name);
        return permission;
    }
}
