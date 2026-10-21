package com.example.demo.auth.oauth2.service;

import static com.example.demo.testdata.auth.AuthTestData.oidcUserRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.auth.oauth2.user.CustomOidcUser;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.user.UserFixtures;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

class CustomOidcUserServiceIT extends ServiceIntegrationSupport {

    @Autowired
    CustomOidcUserService service;

    @Test
    void loadUser_shouldPersistLocalGoogleAccountFromProviderClaimsWithoutRemoteCalls() {
        new UserFixtures(entityManager, transactionManager).role();
        OidcUser principal = service.loadUser(oidcUserRequest("google"));

        assertThat(principal).isInstanceOf(CustomOidcUser.class);

        Long userId = ((CustomOidcUser) principal).getUser().getId();

        assertThat(
            jdbc.queryForObject(
                "SELECT user_id FROM social_accounts WHERE provider_user_id=?",
                Long.class,
                "google-user-1"
            )
        ).isEqualTo(userId);
        assertThat(principal.getSubject()).isEqualTo("google-user-1");
    }

    @Test
    void loadUser_shouldRejectUnsupportedRegistrationBeforeCreatingLocalUser() {
        OAuth2AuthenticationException exception = assertThrows(
            OAuth2AuthenticationException.class,
            () -> service.loadUser(oidcUserRequest("other"))
        );

        assertThat(exception.getError().getErrorCode()).isEqualTo("unsupported_social_provider");
        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM social_accounts", Integer.class)
        ).isZero();
    }
}
