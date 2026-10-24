package com.example.demo.auth.security;

import static com.example.demo.testdata.user.UserTestData.activeUser;
import static com.example.demo.testdata.user.UserTestData.adminUser;
import static com.example.demo.testdata.user.UserTestData.user;
import static com.example.demo.testdata.user.UserTestData.userRole;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CustomUserDetailsTest {

    @Test
    void getUsername_shouldReturnLocalUsername() {
        assertThat(new CustomUserDetails(activeUser()).getUsername()).isEqualTo("alice");
    }

    @Test
    void getPassword_shouldReturnEncodedPassword() {
        User user = activeUser();
        user.setPassword("encoded");

        assertThat(new CustomUserDetails(user).getPassword()).isEqualTo("encoded");
    }

    @Test
    void getAuthorities_shouldMapRolesAndPermissionsWithoutDuplicates() {
        User user = adminUser();
        user.getRoles().add(userRole());

        assertThat(new CustomUserDetails(user).getAuthorities())
            .extracting("authority")
            .contains("ROLE_ADMIN", "ROLE_USER", "PROFILE_MANAGE")
            .doesNotHaveDuplicates();
    }

    @Test
    void getAuthorities_shouldReturnEmpty_whenRolesAreMissing() {
        assertThat(new CustomUserDetails(user()).getAuthorities()).isEmpty();
    }

    @Test
    void isAccountNonExpired_shouldReturnTrue() {
        assertThat(new CustomUserDetails(activeUser()).isAccountNonExpired()).isTrue();
    }

    @ParameterizedTest(name = "status={0} → unlocked={1}")
    @CsvSource({ "ACTIVE,true", "INACTIVE,true", "SUSPENDED,false", "BANNED,false" })
    void isAccountNonLocked_shouldReflectAccountStatus(AccountStatus status, boolean unlocked) {
        User user = activeUser();
        user.setAccountStatus(status);

        assertThat(new CustomUserDetails(user).isAccountNonLocked()).isEqualTo(unlocked);
    }

    @Test
    void isCredentialsNonExpired_shouldReturnTrue() {
        assertThat(new CustomUserDetails(activeUser()).isCredentialsNonExpired()).isTrue();
    }

    @ParameterizedTest(name = "status={0} → enabled={1}")
    @CsvSource({ "ACTIVE,true", "INACTIVE,false", "SUSPENDED,false", "BANNED,false" })
    void isEnabled_shouldRequireActiveAccount(AccountStatus status, boolean enabled) {
        User user = activeUser();
        user.setAccountStatus(status);

        assertThat(new CustomUserDetails(user).isEnabled()).isEqualTo(enabled);
    }
}
