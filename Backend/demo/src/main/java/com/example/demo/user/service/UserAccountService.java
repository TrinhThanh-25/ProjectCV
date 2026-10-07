package com.example.demo.user.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.RoleName;
import com.example.demo.user.repository.RoleRepository;
import com.example.demo.user.repository.UserRepository;

@Service
public class UserAccountService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public UserAccountService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User getRequiredUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    public Optional<User> findAuthenticationUser(String username) {
        Optional<User> user = userRepository.findByUsername(username);
        user.ifPresent(account -> {
            if (account.getRoles() != null) {
                account.getRoles().forEach(role -> {
                    if (role.getPermissions() != null) {
                        role.getPermissions().size();
                    }
                });
            }
        });
        return user;
    }

    public Optional<User> findUserByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        return userRepository.findByEmail(email);
    }

    public User registerSocialUser(String email, String displayName, String imageUrl) {
        User user = new User();
        user.setUsername("social_" + UUID.randomUUID());
        user.setEmail(email);
        user.setDisplayName(displayName);
        user.setProfileImageUrl(imageUrl);
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setRoles(List.of(
                roleRepository.findByRoleName(RoleName.USER)
                        .orElseThrow(() -> new IllegalStateException("Default USER role not found"))
        ));
        return userRepository.save(user);
    }

    public User registerUser(String username, String password) {
        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Username already exists");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setRoles(List.of(
                roleRepository.findByRoleName(RoleName.USER)
                        .orElseThrow(() -> new IllegalStateException("Default USER role not found"))
        ));
        userRepository.save(user);
        return user;
    }

    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User user = getRequiredUser(userId);
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Current password is incorrect"
            );
        }
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New password must be different from current password"
            );
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }
}
