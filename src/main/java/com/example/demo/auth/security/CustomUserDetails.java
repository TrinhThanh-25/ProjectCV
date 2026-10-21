package com.example.demo.auth.security;

import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class CustomUserDetails implements UserDetails {

    private final User user;

    public CustomUserDetails(User user) {
        this.user = user;
    }

    @Override
    public String getUsername() {
        return user.getUsername();
    }

    @Override
    public String getPassword() {
        return user.getPassword();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (user.getRoles() == null) {
            return List.of();
        }

        Collection<GrantedAuthority> authorities = new LinkedHashSet<>();
        user.getRoles().forEach(role -> {
            if (role.getRoleName() != null) {
                authorities.add(new SimpleGrantedAuthority("ROLE_" + role.getRoleName().name()));
            }
            if (role.getPermissions() != null) {
                role.getPermissions()
                    .stream()
                    .filter(permission -> permission.getPermissionName() != null)
                    .map(permission ->
                        new SimpleGrantedAuthority(permission.getPermissionName().name())
                    )
                    .forEach(authorities::add);
            }
        });

        return authorities;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return (
            user.getAccountStatus() != AccountStatus.SUSPENDED &&
            user.getAccountStatus() != AccountStatus.BANNED
        );
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return user.getAccountStatus() == AccountStatus.ACTIVE;
    }
}
