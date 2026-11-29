package com.example.demo.auth.oauth2.service;

import static com.example.demo.testdata.auth.AuthTestData.googleUserInfo;
import static com.example.demo.testdata.auth.AuthTestData.oidcUserRequest;
import static com.example.demo.testdata.user.UserTestData.activeUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.anyMap;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.auth.oauth2.enums.SocialProvider;
import com.example.demo.auth.oauth2.service.impl.CustomOidcUserServiceImpl;
import com.example.demo.auth.oauth2.service.impl.SocialAuthenticationServiceImpl;
import com.example.demo.auth.oauth2.user.CustomOidcUser;
import com.example.demo.auth.oauth2.user.OAuth2UserInfo;
import com.example.demo.auth.oauth2.user.OAuth2UserInfoFactory;
import com.example.demo.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

@ExtendWith(MockitoExtension.class)
class CustomOidcUserServiceImplTest {

    @Mock
    OAuth2UserInfoFactory oauth2UserInfoFactory;

    @Mock
    SocialLoginService socialLoginService;

    private CustomOidcUserServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CustomOidcUserServiceImpl(
            oauth2UserInfoFactory,
            socialLoginService,
            new SocialAuthenticationServiceImpl()
        );
    }

    @Test
    void loadUser_shouldAssociateProviderPrincipalWithLocalUser() {
        OAuth2UserInfo info = googleUserInfo();
        User user = activeUser();
        when(oauth2UserInfoFactory.create(eq(SocialProvider.GOOGLE), anyMap())).thenReturn(info);
        when(socialLoginService.getSocialLoginUserEntity(SocialProvider.GOOGLE, info)).thenReturn(
            user
        );

        OidcUser principal = service.loadUser(oidcUserRequest("google"));

        assertThat(principal).isInstanceOf(CustomOidcUser.class);
        assertThat(((CustomOidcUser) principal).getUser()).isSameAs(user);
        assertThat(principal.getSubject()).isEqualTo("google-user-1");
    }

    @Test
    void loadUser_shouldRejectUnsupportedProviderBeforeLoadingUser() {
        OAuth2AuthenticationException exception = assertThrows(
            OAuth2AuthenticationException.class,
            () -> service.loadUser(oidcUserRequest("other"))
        );

        assertThat(exception.getError().getErrorCode()).isEqualTo("unsupported_social_provider");

        verifyNoInteractions(oauth2UserInfoFactory, socialLoginService);
    }

    @Test
    void loadUser_shouldWrapLocalAccountFailureAsSocialLoginError() {
        RuntimeException cause = new IllegalStateException("Account creation failed");
        when(oauth2UserInfoFactory.create(eq(SocialProvider.GOOGLE), anyMap())).thenThrow(cause);
        OAuth2AuthenticationException exception = assertThrows(
            OAuth2AuthenticationException.class,
            () -> service.loadUser(oidcUserRequest("google"))
        );

        assertThat(exception).hasCause(cause);
        assertThat(exception.getError().getErrorCode()).isEqualTo("social_login_failed");

        verifyNoInteractions(socialLoginService);
    }
}
