package com.example.demo.auth.service;

import static com.example.demo.testdata.auth.AuthTestData.googleAttributes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.auth.oauth2.enums.SocialProvider;
import com.example.demo.auth.oauth2.service.SocialLoginService;
import com.example.demo.auth.oauth2.user.GoogleOAuth2UserInfo;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.auth.AuthFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.user.entity.User;
import com.example.demo.user.exception.UserAlreadyExistsException;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SocialLoginServiceIT extends ServiceIntegrationSupport {

    @Autowired
    SocialLoginService service;

    @Test
    void getSocialLoginUserEntity_shouldCommitNewUserCartAndGoogleLink() {
        new UserFixtures(entityManager, transactionManager).role();
        User user = service.getSocialLoginUserEntity(
            SocialProvider.GOOGLE,
            new GoogleOAuth2UserInfo(googleAttributes())
        );

        assertThat(user.getId()).isPositive();
        assertThat(user.getEmail()).isEqualTo("alice@example.com");
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM carts WHERE user_id=?",
                Integer.class,
                user.getId()
            )
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject(
                "SELECT user_id FROM social_accounts WHERE provider_user_id=?",
                Long.class,
                "google-user-1"
            )
        ).isEqualTo(user.getId());
    }

    @Test
    void getSocialLoginUserEntity_shouldReuseExistingLinkWithoutCreatingDuplicateUserOrCart() {
        new UserFixtures(entityManager, transactionManager).role();
        User first = service.getSocialLoginUserEntity(
            SocialProvider.GOOGLE,
            new GoogleOAuth2UserInfo(googleAttributes())
        );
        User second = service.getSocialLoginUserEntity(
            SocialProvider.GOOGLE,
            new GoogleOAuth2UserInfo(googleAttributes())
        );

        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM social_accounts WHERE provider_user_id=?",
                Integer.class,
                "google-user-1"
            )
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM carts WHERE user_id=?",
                Integer.class,
                first.getId()
            )
        ).isEqualTo(1);
    }

    @Test
    void getSocialLoginUserEntity_shouldKeepProviderLink_whenEmailBelongsToDifferentUser() {
        UserFixtures users = new UserFixtures(entityManager, transactionManager);
        Long owner = users.user();
        Long other = users.user();
        Long accountId = new AuthFixtures(entityManager, transactionManager).googleAccount(
            owner,
            "google-user-1"
        );
        Map<String, Object> attributes = new HashMap<>(googleAttributes());
        attributes.put(
            "email",
            jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, other)
        );

        User result = service.getSocialLoginUserEntity(
            SocialProvider.GOOGLE,
            new GoogleOAuth2UserInfo(attributes)
        );

        assertThat(result.getId()).isEqualTo(owner);
        assertThat(
            jdbc.queryForObject(
                "SELECT provider_email FROM social_accounts WHERE id=?",
                String.class,
                accountId
            )
        ).isEqualTo(attributes.get("email"));
        assertThat(
            jdbc.queryForObject(
                "SELECT user_id FROM social_accounts WHERE id=?",
                Long.class,
                accountId
            )
        ).isEqualTo(owner);
    }

    @Test
    void getSocialLoginUserEntity_shouldRejectUnlinkedGoogleAccount_whenLocalEmailAlreadyExists() {
        Long localUserId = new AuthFixtures(entityManager, transactionManager).passwordUser(
            "local-password-hash"
        );
        String email = jdbc.queryForObject(
            "SELECT email FROM users WHERE id=?",
            String.class,
            localUserId
        );
        Map<String, Object> attributes = new HashMap<>(googleAttributes());
        attributes.put("email", email);

        assertThrows(UserAlreadyExistsException.class, () ->
            service.getSocialLoginUserEntity(
                SocialProvider.GOOGLE,
                new GoogleOAuth2UserInfo(attributes)
            )
        );

        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM social_accounts WHERE provider_user_id=?",
                Integer.class,
                "google-user-1"
            )
        ).isZero();
        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email=?", Integer.class, email)
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject("SELECT password FROM users WHERE id=?", String.class, localUserId)
        ).isEqualTo("local-password-hash");
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM carts WHERE user_id=?",
                Integer.class,
                localUserId
            )
        ).isZero();
    }
}
