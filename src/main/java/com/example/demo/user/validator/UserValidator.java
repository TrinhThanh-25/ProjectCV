package com.example.demo.user.validator;

import com.example.demo.user.entity.User;
import com.example.demo.user.exception.IncorrectCurrentPasswordException;
import com.example.demo.user.exception.InvalidPasswordException;
import com.example.demo.user.exception.PasswordReuseException;
import com.example.demo.user.exception.UserAlreadyExistsException;
import com.example.demo.user.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserValidator {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public void validateUsernameAvailable(String username, Long excludedUserId) {
        if (
            username != null &&
            (excludedUserId == null
                ? userRepository.existsByUsername(username)
                : userRepository.existsByUsernameAndIdNot(username, excludedUserId))
        ) {
            throw new UserAlreadyExistsException("Username already exists");
        }
    }

    public void validateEmailAvailable(String email, Long excludedUserId) {
        if (
            email != null &&
            (excludedUserId == null
                ? userRepository.existsByEmail(email)
                : userRepository.existsByEmailAndIdNot(email, excludedUserId))
        ) {
            throw new UserAlreadyExistsException("Email already exists");
        }
    }

    public void validatePasswordChange(User user, String currentPassword, String newPassword) {
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IncorrectCurrentPasswordException("Current password is incorrect");
        }
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new PasswordReuseException(
                "New password must be different from current password"
            );
        }
    }

    public void validateNewPassword(String password) {
        if (
            password == null ||
            password.isBlank() ||
            password.length() < 8 ||
            password.getBytes(StandardCharsets.UTF_8).length > 72
        ) {
            throw new InvalidPasswordException(
                "Password must contain at least 8 characters and at most 72 UTF-8 bytes"
            );
        }
    }
}
