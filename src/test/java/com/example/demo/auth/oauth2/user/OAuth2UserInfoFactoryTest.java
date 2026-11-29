package com.example.demo.auth.oauth2.user;

import static com.example.demo.testdata.auth.AuthTestData.googleAttributes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import com.example.demo.auth.oauth2.enums.SocialProvider;
import com.example.demo.auth.oauth2.exception.InvalidSocialAccountStateException;
import com.example.demo.auth.oauth2.service.SocialAccountService;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OAuth2UserInfoFactoryTest {

    @Mock
    SocialAccountService socialAccountService;

    @InjectMocks
    OAuth2UserInfoFactory factory;

    @Test
    void create_shouldReturnGoogleUserInfoAfterValidatingIdentifier() {
        OAuth2UserInfo result = factory.create(SocialProvider.GOOGLE, googleAttributes());

        assertThat(result).isInstanceOf(GoogleOAuth2UserInfo.class);
        assertThat(result.getProviderUserId()).isEqualTo("google-user-1");

        verify(socialAccountService).validateProviderUserId("google-user-1");
    }

    @Test
    void create_shouldPropagateMissingIdentifierRejection() {
        doThrow(new InvalidSocialAccountStateException("Missing identifier"))
            .when(socialAccountService)
            .validateProviderUserId(null);

        assertThrows(InvalidSocialAccountStateException.class, () ->
            factory.create(SocialProvider.GOOGLE, Map.of())
        );
    }
}
