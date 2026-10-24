package com.example.demo.auth.oauth2.user;

import static com.example.demo.testdata.auth.AuthTestData.googleUserInfo;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class GoogleOAuth2UserInfoTest {

    @Test
    void getProviderUserId_shouldReadSubject() {
        assertThat(googleUserInfo().getProviderUserId()).isEqualTo("google-user-1");
    }

    @Test
    void getEmail_shouldReadEmail() {
        assertThat(googleUserInfo().getEmail()).isEqualTo("alice@example.com");
    }

    @ParameterizedTest(name = "email={0} → absent")
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void getEmail_shouldTreatMissingOrBlankEmailAsAbsent(String email) {
        Map<String, Object> attributes =
            email == null ? Map.of("sub", "1") : Map.of("sub", "1", "email", email);

        assertThat(new GoogleOAuth2UserInfo(attributes).getEmail()).isNull();
    }

    @Test
    void getEmail_shouldIgnoreNonStringAttribute() {
        assertThat(new GoogleOAuth2UserInfo(Map.of("email", 123)).getEmail()).isNull();
    }

    @Test
    void getName_shouldReadName() {
        assertThat(googleUserInfo().getName()).isEqualTo("Alice");
    }

}
