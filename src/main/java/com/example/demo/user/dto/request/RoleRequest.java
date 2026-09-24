package com.example.demo.user.dto.request;

import com.example.demo.user.enums.RoleName;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RoleRequest {
    private RoleName roleName;
}
