package com.example.demo.user.service;

import static com.example.demo.testdata.common.UniqueTestData.unique;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.EngagementFixtures;
import com.example.demo.fixture.engagement.ReviewFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.UserProfileResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.RoleName;
import com.example.demo.user.exception.IncorrectCurrentPasswordException;
import com.example.demo.user.exception.PasswordReuseException;
import com.example.demo.user.exception.UserAlreadyExistsException;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

class UserServiceIT extends ServiceIntegrationSupport {

    private EngagementFixtures engagement;

    private UserFixtures users;

    private ProductFixtures products;

    private OrderFixtures orders;

    private ReviewFixtures reviews;

    @Autowired
    UserService service;

    @Autowired
    PasswordEncoder encoder;

    @BeforeEach
    void setUpFixtures() {
        engagement = new EngagementFixtures(entityManager, transactionManager);
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
        reviews = new ReviewFixtures(entityManager, transactionManager);
    }

    @Test
    void getUser_shouldReturnUsableResponseAfterServiceTransactionCloses() {
        Long user = users.user();
        UserResponse response = service.getUser(user);

        assertThat(response.getId()).isEqualTo(user);
        assertThat(response.getUsername()).isNotNull();
    }

    @Test
    void getUserProfile_shouldIncludeShopFollowAndReviewStatistics() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long follower = users.user();
        engagement.follow(follower, catalog.shopId(), Instant.now());
        reviews.review(orders.purchase(follower, catalog, OrderStatus.COMPLETED), 4);
        UserProfileResponse profile = service.getUserProfile(catalog.ownerId());

        assertThat(profile.getFollowerCount()).isEqualTo(1L);
        assertThat(profile.getRating()).isEqualTo(4.0);
    }

    @Test
    void getUserProfile_shouldReturnUsableResponseAfterServiceTransactionCloses() {
        Long user = users.user();

        assertThat(service.getUserProfile(user).getJoinedAt()).isNotNull();
    }

    @Test
    void updateUser_shouldPersistEditableFields() {
        Long id = users.user();
        Instant joinedAt = service.getUserProfile(id).getJoinedAt();
        UserRequest request = new UserRequest();
        request.setUsername(unique("updated_"));
        request.setEmail(unique("email_") + "@example.test");
        request.setDisplayName("Updated name");
        service.updateUser(id, request);

        assertThat(service.getUser(id).getDisplayName()).isEqualTo("Updated name");
        assertThat(service.getUserProfile(id).getJoinedAt()).isEqualTo(joinedAt);
    }

    @Test
    void updateUser_shouldPreserveEmail_whenNewEmailIsDuplicated() {
        Long id = users.user();
        Long other = users.user();
        UserRequest request = new UserRequest();
        request.setUsername(unique("updated_"));
        request.setEmail(unique("email_") + "@example.test");
        request.setDisplayName("Updated name");
        service.updateUser(id, request);
        String original = service.getUser(id).getEmail();
        request.setEmail(
            jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, other)
        );

        assertThrows(UserAlreadyExistsException.class, () -> service.updateUser(id, request));
        assertThat(service.getUser(id).getEmail()).isEqualTo(original);
    }

    @Test
    void getRegisteredUserEntity_shouldPersistEncodedPasswordRoleAndJoinedAt() {
        users.role();
        String username = unique("registered_");
        User registered = service.getRegisteredUserEntity(username, "password123");
        Long id = registered.getId();
        User loaded = service.getUserEntity(id);

        assertThat(encoder.matches("password123", loaded.getPassword())).isTrue();
        assertThat(loaded.getAccountStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(loaded.getJoinedAt()).isNotNull();
        assertThat(service.getUserRoles(id).getFirst().getRoleName()).isEqualTo(RoleName.USER);
    }

    @Test
    void getRegisteredUserEntity_shouldRejectDuplicateUsername() {
        users.role();
        String username = unique("registered_");
        User registered = service.getRegisteredUserEntity(username, "password123");

        assertThrows(UserAlreadyExistsException.class, () ->
            service.getRegisteredUserEntity(username, "password123")
        );
    }

    @Test
    void changePassword_shouldRejectIncorrectCurrentPassword() {
        users.role();
        User user = service.getRegisteredUserEntity(unique("password_"), "password123");

        assertThrows(IncorrectCurrentPasswordException.class, () ->
            service.changePassword(user.getId(), "wrong", "new-password")
        );
    }

    @Test
    void changePassword_shouldRejectPasswordReuse() {
        users.role();
        User user = service.getRegisteredUserEntity(unique("password_"), "password123");

        assertThrows(PasswordReuseException.class, () ->
            service.changePassword(user.getId(), "password123", "password123")
        );
    }

    @Test
    void changePassword_shouldPersistNewPassword() {
        users.role();
        User user = service.getRegisteredUserEntity(unique("password_"), "password123");
        service.changePassword(user.getId(), "password123", "new-password");

        assertThat(
            encoder.matches("new-password", service.getUserEntity(user.getId()).getPassword())
        ).isTrue();
    }
}
