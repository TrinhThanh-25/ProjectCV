package com.example.demo.user.validator;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.user.entity.User;
import com.example.demo.user.exception.IncorrectCurrentPasswordException;
import com.example.demo.user.exception.InvalidPasswordException;
import com.example.demo.user.exception.PasswordReuseException;
import com.example.demo.user.exception.UserAlreadyExistsException;
import com.example.demo.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserValidatorTest {

    @Mock
    UserRepository userRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    private UserValidator validator;

    @BeforeEach
    void setUp() {
        validator = new UserValidator(userRepository, passwordEncoder);
    }

    @Test
    void validateUsernameAvailable_shouldAcceptAvailableUsername_whenRegisteringUser() {
        assertDoesNotThrow(() -> validator.validateUsernameAvailable("alice", null));

        verify(userRepository).existsByUsername("alice");
    }

    @Test
    void validateUsernameAvailable_shouldRejectUsername_whenAlreadyRegistered() {
        when(userRepository.existsByUsername("alice")).thenReturn(true);

        assertThrows(UserAlreadyExistsException.class, () ->
            validator.validateUsernameAvailable("alice", null)
        );
    }

    @Test
    void validateUsernameAvailable_shouldExcludeCurrentUser() {
        assertDoesNotThrow(() -> validator.validateUsernameAvailable("alice", 1L));

        verify(userRepository).existsByUsernameAndIdNot("alice", 1L);
        verifyNoMoreInteractions(userRepository);
    }

    @Test
    void validateUsernameAvailable_shouldRejectUsername_whenOwnedByAnotherUser() {
        when(userRepository.existsByUsernameAndIdNot("alice", 1L)).thenReturn(true);

        assertThrows(UserAlreadyExistsException.class, () ->
            validator.validateUsernameAvailable("alice", 1L)
        );
    }

    @ParameterizedTest(name = "excluded user ID={0}; missing username must not trigger lookup")
    @NullSource
    @ValueSource(longs = 1L)
    void validateUsernameAvailable_shouldSkipLookup_whenUsernameIsNull(Long userId) {
        validator.validateUsernameAvailable(null, userId);

        verifyNoInteractions(userRepository);
    }

    @Test
    void validateEmailAvailable_shouldAcceptAvailableEmail_whenRegisteringUser() {
        assertDoesNotThrow(() -> validator.validateEmailAvailable("alice@example.com", null));

        verify(userRepository).existsByEmail("alice@example.com");
    }

    @Test
    void validateEmailAvailable_shouldRejectEmail_whenAlreadyRegistered() {
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);

        assertThrows(UserAlreadyExistsException.class, () ->
            validator.validateEmailAvailable("alice@example.com", null)
        );
    }

    @Test
    void validateEmailAvailable_shouldExcludeCurrentUser() {
        assertDoesNotThrow(() -> validator.validateEmailAvailable("alice@example.com", 1L));

        verify(userRepository).existsByEmailAndIdNot("alice@example.com", 1L);
        verifyNoMoreInteractions(userRepository);
    }

    @Test
    void validateEmailAvailable_shouldRejectEmail_whenOwnedByAnotherUser() {
        when(userRepository.existsByEmailAndIdNot("alice@example.com", 1L)).thenReturn(true);

        assertThrows(UserAlreadyExistsException.class, () ->
            validator.validateEmailAvailable("alice@example.com", 1L)
        );
    }

    @ParameterizedTest(name = "excluded user ID={0}; missing email must not trigger lookup")
    @NullSource
    @ValueSource(longs = 1L)
    void validateEmailAvailable_shouldSkipLookup_whenEmailIsNull(Long userId) {
        validator.validateEmailAvailable(null, userId);

        verifyNoInteractions(userRepository);
    }

    @Test
    void validatePasswordChange_shouldRejectIncorrectCurrentPasswordBeforeReuseCheck() {
        User user = User.builder().password("hash").build();

        assertThrows(IncorrectCurrentPasswordException.class, () ->
            validator.validatePasswordChange(user, "wrong", "new-password")
        );

        verify(passwordEncoder).matches("wrong", "hash");
        verifyNoMoreInteractions(passwordEncoder);
    }

    @Test
    void validatePasswordChange_shouldRejectReuseOfCurrentPassword() {
        User user = User.builder().password("hash").build();
        when(passwordEncoder.matches("current-password", "hash")).thenReturn(true);

        assertThrows(PasswordReuseException.class, () ->
            validator.validatePasswordChange(user, "current-password", "current-password")
        );
    }

    @Test
    void validatePasswordChange_shouldAcceptCorrectCurrentPasswordAndDifferentNewPassword() {
        User user = User.builder().password("hash").build();
        when(passwordEncoder.matches("current-password", "hash")).thenReturn(true);

        assertDoesNotThrow(() ->
            validator.validatePasswordChange(user, "current-password", "new-password")
        );

        verify(passwordEncoder).matches("new-password", "hash");
    }

    @ParameterizedTest(
        name = "password=[{0}] must be present, nonblank and at least eight characters"
    )
    @NullAndEmptySource
    @ValueSource(strings = { "        ", "short", "1234567" })
    void validateNewPassword_shouldRejectPassword_whenMissingBlankOrTooShort(String password) {
        assertThrows(InvalidPasswordException.class, () -> validator.validateNewPassword(password));
    }

    @ParameterizedTest(name = "character={0}, repetitions={1} → accepted password length")
    @CsvSource({ "a, 8", "a, 72", "á, 36" })
    void validateNewPassword_shouldAcceptPasswordsWithinCharacterAndByteLimits(
        String character,
        int repetitions
    ) {
        assertDoesNotThrow(() -> validator.validateNewPassword(character.repeat(repetitions)));
    }

    @ParameterizedTest(name = "character={0}, repetitions={1} → exceeds 72 UTF-8 bytes")
    @CsvSource({ "a, 73", "á, 37" })
    void validateNewPassword_shouldRejectPasswordsExceedingUtf8ByteLimit(
        String character,
        int repetitions
    ) {
        assertThrows(InvalidPasswordException.class, () ->
            validator.validateNewPassword(character.repeat(repetitions))
        );
    }
}
