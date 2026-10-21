package com.example.demo.user.dto.response;

import com.example.demo.user.enums.RoleName;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RoleResponse {

    private Long id;
    private RoleName roleName;
    private List<PermissionResponse> permissions;
}
