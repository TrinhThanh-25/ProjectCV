package com.example.demo.auth.oauth2.user;

import static com.example.demo.testdata.auth.AuthTestData.oidcUser;
import static com.example.demo.testdata.user.UserTestData.activeUser;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

class CustomOidcUserTest {

    private final OidcUser delegate = oidcUser();

    private final User user = activeUser();

    private final CustomOidcUser principal = new CustomOidcUser(delegate, user);

    @Test
    void getUser_shouldReturnLocalUser() {
        assertThat(principal.getUser()).isSameAs(user);
    }

    @Test
    void getClaims_shouldReturnProviderClaims() {
        assertThat(principal.getClaims()).isEqualTo(delegate.getClaims());
    }

    @Test
    void getUserInfo_shouldReturnProviderUserInfo() {
        assertThat(principal.getUserInfo()).isSameAs(delegate.getUserInfo());
    }

    @Test
    void getIdToken_shouldReturnProviderIdToken() {
        assertThat(principal.getIdToken()).isSameAs(delegate.getIdToken());
    }

    @Test
    void getAttributes_shouldReturnProviderAttributes() {
        assertThat(principal.getAttributes()).isEqualTo(delegate.getAttributes());
    }

    @Test
    void getAuthorities_shouldReturnProviderAuthorities() {
        assertThat(principal.getAuthorities()).extracting("authority").containsExactly("OIDC_USER");
    }

    @Test
    void getName_shouldReturnProviderSubject() {
        assertThat(principal.getName()).isEqualTo("google-user-1");
    }
}
