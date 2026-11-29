package com.example.demo.auth.service;

import static com.example.demo.testdata.user.UserTestData.activeUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.example.demo.auth.service.impl.CustomUserDetailsServiceImpl;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceImplTest {

    @Mock
    UserService userService;

    @InjectMocks
    CustomUserDetailsServiceImpl service;

    @Test
    void loadUserByUsername_shouldExposeLocalCredentialsAndAuthorities() {
        User user = activeUser();
        user.setPassword("encoded-password");
        when(userService.getUserEntity("alice")).thenReturn(user);

        UserDetails details = service.loadUserByUsername("alice");

        assertThat(details.getUsername()).isEqualTo("alice");
        assertThat(details.getPassword()).isEqualTo("encoded-password");
        assertThat(details.getAuthorities())
            .extracting("authority")
            .containsExactly("ROLE_USER", "PROFILE_MANAGE");
    }

    @Test
    void loadUserByUsername_shouldTranslateMissingUserToAuthenticationException() {
        ResourceNotFoundException cause = new ResourceNotFoundException("Missing");
        when(userService.getUserEntity("missing")).thenThrow(cause);

        UsernameNotFoundException exception = assertThrows(UsernameNotFoundException.class, () ->
            service.loadUserByUsername("missing")
        );

        assertThat(exception).hasMessage("User not found").hasCause(cause);
    }
}
