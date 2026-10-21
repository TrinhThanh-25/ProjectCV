package com.example.demo.testdata.user;

import static com.example.demo.testdata.common.TimeTestData.EVENT_TIME;
import static com.example.demo.testdata.common.TimeTestData.PAST;

import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.entity.Permission;
import com.example.demo.user.entity.Role;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.Gender;
import com.example.demo.user.enums.PermissionName;
import com.example.demo.user.enums.RoleName;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public final class UserTestData {

    private UserTestData() {}

    public static User user() {
        return User.builder().id(1L).username("alice").build();
    }

    public static User activeUser() {
        User user = user();
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setJoinedAt(EVENT_TIME);
        user.setRoles(new LinkedHashSet<>(List.of(userRole())));
        return user;
    }

    public static User inactiveUser() {
        User user = activeUser();
        user.setAccountStatus(AccountStatus.INACTIVE);
        return user;
    }

    public static User suspendedUser() {
        User user = activeUser();
        user.setAccountStatus(AccountStatus.SUSPENDED);
        return user;
    }

    public static User bannedUser() {
        User user = activeUser();
        user.setAccountStatus(AccountStatus.BANNED);
        return user;
    }

    public static User adminUser() {
        User user = activeUser();
        user.setRoles(new LinkedHashSet<>(List.of(adminRole())));
        return user;
    }

    public static User profileUser() {
        User user = activeUser();
        user.setDisplayName("Alice");
        user.setEmail("alice@example.com");
        user.setPhoneNumber("0901234567");
        user.setProfileImageUrl("https://example.com/avatar.png");
        return user;
    }

    public static UserRequest userRequest() {
        UserRequest request = new UserRequest();
        request.setUsername("alice");
        request.setDisplayName("Alice");
        request.setEmail("alice@example.com");
        request.setPhoneNumber("0901234567");
        request.setGender(Gender.FEMALE);
        request.setDateOfBirth(PAST.plusDays(1));
        return request;
    }

    public static Role userRole() {
        return role(RoleName.USER, PermissionName.PROFILE_MANAGE);
    }

    public static Role adminRole() {
        return role(RoleName.ADMIN, PermissionName.values());
    }

    public static Role role(RoleName name, PermissionName... permissions) {
        Role role = new Role();
        role.setId((long) name.ordinal() + 1);
        role.setRoleName(name);
        List<Permission> entities = new ArrayList<>();
        for (PermissionName permission : permissions) {
            entities.add(permission(permission));
        }
        role.setPermissions(entities);
        return role;
    }

    public static Permission permission(PermissionName name) {
        Permission permission = new Permission();
        permission.setId((long) name.ordinal() + 1);
        permission.setPermissionName(name);
        return permission;
    }
}
