package com.example.demo.auth.service;

import static com.example.demo.testdata.auth.AuthTestData.googleAccount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.demo.auth.oauth2.entity.SocialAccount;
import com.example.demo.auth.oauth2.enums.SocialProvider;
import com.example.demo.auth.oauth2.exception.InvalidSocialAccountStateException;
import com.example.demo.auth.oauth2.repository.SocialAccountRepository;
import com.example.demo.auth.oauth2.service.impl.SocialAccountServiceImpl;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SocialAccountServiceImplTest {

    @Mock
    SocialAccountRepository socialAccountRepository;

    @InjectMocks
    SocialAccountServiceImpl service;

    @Test
    void getSocialAccountEntity_shouldReturnAccountMatchingProviderAndIdentifier() {
        SocialAccount account = googleAccount();
        when(
            socialAccountRepository.findByProviderAndProviderUserId(
                SocialProvider.GOOGLE,
                "google-user-1"
            )
        ).thenReturn(Optional.of(account));

        assertThat(
            service.getSocialAccountEntity(SocialProvider.GOOGLE, "google-user-1")
        ).containsSame(account);
    }

    @Test
    void getSocialAccountEntity_shouldReturnEmpty_whenAccountDoesNotExist() {
        assertThat(service.getSocialAccountEntity(SocialProvider.GOOGLE, "missing")).isEmpty();
    }

    @Test
    void saveSocialAccount_shouldPersistAccount() {
        SocialAccount account = googleAccount();

        service.saveSocialAccount(account);

        verify(socialAccountRepository).save(account);
    }

    @ParameterizedTest(name = "provider user ID={0} → rejected")
    @NullAndEmptySource
    @ValueSource(strings = { " ", "\t" })
    void validateProviderUserId_shouldRejectMissingOrBlankIdentifier(String identifier) {
        assertThrows(InvalidSocialAccountStateException.class, () ->
            service.validateProviderUserId(identifier)
        );
    }

    @Test
    void validateProviderUserId_shouldAcceptNonBlankIdentifier() {
        assertDoesNotThrow(() -> service.validateProviderUserId("google-user-1"));
    }

    @Test
    void getLinkedUserEntity_shouldReturnUserFromProviderLink() {
        SocialAccount account = googleAccount();

        assertThat(service.getLinkedUserEntity(account)).isSameAs(account.getUser());
    }

    @Test
    void getLinkedUserEntity_shouldRejectAccountWithoutUser() {
        SocialAccount account = googleAccount();
        account.setUser(null);

        assertThrows(InvalidSocialAccountStateException.class, () ->
            service.getLinkedUserEntity(account)
        );
    }
}
