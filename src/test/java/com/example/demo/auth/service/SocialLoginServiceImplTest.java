package com.example.demo.auth.service;

import static com.example.demo.testdata.auth.AuthTestData.googleAccount;
import static com.example.demo.testdata.auth.AuthTestData.googleAttributes;
import static com.example.demo.testdata.auth.AuthTestData.googleUserInfo;
import static com.example.demo.testdata.user.UserTestData.activeUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.auth.oauth2.entity.SocialAccount;
import com.example.demo.auth.oauth2.enums.SocialProvider;
import com.example.demo.auth.oauth2.exception.InvalidSocialAccountStateException;
import com.example.demo.auth.oauth2.service.SocialAccountService;
import com.example.demo.auth.oauth2.service.impl.SocialLoginServiceImpl;
import com.example.demo.auth.oauth2.user.GoogleOAuth2UserInfo;
import com.example.demo.cart.service.CartService;
import com.example.demo.user.entity.User;
import com.example.demo.user.exception.UserAlreadyExistsException;
import com.example.demo.user.service.UserService;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SocialLoginServiceImplTest {

    @Mock
    SocialAccountService socialAccountService;

    @Mock
    UserService userService;

    @Mock
    CartService cartService;

    @InjectMocks
    SocialLoginServiceImpl service;

    @Test
    void getSocialLoginUserEntity_shouldRefreshExistingLinkWithoutCreatingUser() {
        SocialAccount account = googleAccount();
        when(
            socialAccountService.getSocialAccountEntity(SocialProvider.GOOGLE, "google-user-1")
        ).thenReturn(Optional.of(account));
        when(socialAccountService.getLinkedUserEntity(account)).thenReturn(account.getUser());
        Instant before = Instant.now();

        assertThat(
            service.getSocialLoginUserEntity(SocialProvider.GOOGLE, googleUserInfo())
        ).isSameAs(account.getUser());

        assertThat(account.getLastLoginAt()).isBetween(before, Instant.now());
        assertThat(account.getProviderEmail()).isEqualTo("alice@example.com");

        verify(socialAccountService).saveSocialAccount(account);
        verifyNoInteractions(cartService, userService);
    }

    @Test
    void getSocialLoginUserEntity_shouldRejectExistingEmailWithoutLinkingLocalAccount() {
        when(
            userService.getRegisteredSocialUserEntity(
                "alice@example.com",
                "Alice"
            )
        ).thenThrow(new UserAlreadyExistsException("Email already exists"));

        assertThrows(UserAlreadyExistsException.class, () ->
            service.getSocialLoginUserEntity(SocialProvider.GOOGLE, googleUserInfo())
        );

        verify(socialAccountService, never()).saveSocialAccount(any());
        verifyNoInteractions(cartService);
    }

    @Test
    void getSocialLoginUserEntity_shouldRegisterUserCreateCartAndSaveNewLink() {
        User user = activeUser();
        when(
            userService.getRegisteredSocialUserEntity(
                "alice@example.com",
                "Alice"
            )
        ).thenReturn(user);
        Instant before = Instant.now();

        assertThat(
            service.getSocialLoginUserEntity(SocialProvider.GOOGLE, googleUserInfo())
        ).isSameAs(user);

        verify(cartService).createCartForUser(user);

        ArgumentCaptor<SocialAccount> captor = ArgumentCaptor.forClass(SocialAccount.class);

        verify(socialAccountService).saveSocialAccount(captor.capture());

        SocialAccount account = captor.getValue();

        assertThat(account.getUser()).isSameAs(user);
        assertThat(account.getProvider()).isEqualTo(SocialProvider.GOOGLE);
        assertThat(account.getProviderUserId()).isEqualTo("google-user-1");
        assertThat(account.getProviderEmail()).isEqualTo("alice@example.com");
        assertThat(account.getLinkedAt()).isBetween(before, Instant.now());
        assertThat(account.getLastLoginAt()).isEqualTo(account.getLinkedAt());

    }

    @ParameterizedTest(name = "provider email={0} → absent email")
    @NullSource
    @ValueSource(strings = { "", "   " })
    void getSocialLoginUserEntity_shouldRegisterWithoutEmail_whenProviderEmailIsMissingOrBlank(
        String email
    ) {
        Map<String, Object> attributes = new HashMap<>(googleAttributes());
        attributes.put("email", email);
        User user = activeUser();
        when(
            userService.getRegisteredSocialUserEntity(
                null,
                "Alice"
            )
        ).thenReturn(user);

        GoogleOAuth2UserInfo userInfo = new GoogleOAuth2UserInfo(attributes) {
            @Override
            public String getEmail() {
                return email;
            }
        };

        User result = service.getSocialLoginUserEntity(SocialProvider.GOOGLE, userInfo);

        assertThat(result).isSameAs(user);
        ArgumentCaptor<SocialAccount> captor = ArgumentCaptor.forClass(SocialAccount.class);

        verify(socialAccountService).saveSocialAccount(captor.capture());
        verify(cartService).createCartForUser(user);

        assertThat(captor.getValue().getProviderEmail()).isNull();
        assertThat(captor.getValue().getUser()).isSameAs(user);
    }

    @ParameterizedTest(name = "provider ID={0} → rejected before persistence")
    @NullSource
    @ValueSource(strings = { "", "   " })
    void getSocialLoginUserEntity_shouldRejectInvalidProviderIdBeforeCreatingUserCartOrLink(
        String providerId
    ) {
        Map<String, Object> attributes = new HashMap<>(googleAttributes());
        attributes.put("sub", providerId);
        doThrow(new InvalidSocialAccountStateException("Provider ID"))
            .when(socialAccountService)
            .validateProviderUserId(null);

        assertThrows(InvalidSocialAccountStateException.class, () ->
            service.getSocialLoginUserEntity(
                SocialProvider.GOOGLE,
                new GoogleOAuth2UserInfo(attributes)
            )
        );

        verifyNoInteractions(userService, cartService);
        verify(socialAccountService, never()).getSocialAccountEntity(any(), any());
        verify(socialAccountService, never()).saveSocialAccount(any());
    }
}
