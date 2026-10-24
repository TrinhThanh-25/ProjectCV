package com.example.demo.user.converter;

import static com.example.demo.testdata.media.ImageUploadTestData.image;
import static com.example.demo.testdata.user.UserTestData.profileUser;
import static com.example.demo.testdata.user.UserTestData.userRequest;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.UserProfileResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.dto.response.UserSummaryResponse;
import com.example.demo.user.entity.Role;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.Gender;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.Test;

class UserConverterTest {

    private final UserConverter converter = new UserConverter();

    private final LocalDateTime birth = LocalDateTime.of(2000, 1, 2, 0, 0);

    private final Instant joined = Instant.parse("2025-01-02T03:30:00Z");

    @Test
    void toResponse_shouldMapAllFields() {
        UserResponse result = converter.toResponse(user());

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(expectedUser());
    }

    @Test
    void toSummaryResponse_shouldMapAllSummaryFields() {
        UserSummaryResponse result = converter.toSummaryResponse(user());

        assertThat(result)
            .extracting("id", "username", "displayName", "profileImageId")
            .containsExactly(
                1L, "alice", "Alice", 22L
            );
    }

    @Test
    void toProfileResponse_shouldMapAllProfileFieldsAndSuppliedStatistics() {
        UserProfileResponse result = converter.toProfileResponse(user(), 3L, 8L, 4.5);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                UserProfileResponse.builder()
                    .username("alice")
                    .profileImageId(22L)
                    .followingCount(3L)
                    .followerCount(8L)
                    .rating(4.5)
                    .joinedAt(joined)
                    .build()
            );
    }

    @Test
    void toProfileResponse_shouldPreserveMissingJoinedDateAndStatistics() {
        User user = user();
        user.setJoinedAt(null);

        UserProfileResponse result = converter.toProfileResponse(user, null, null, null);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                UserProfileResponse.builder()
                    .username("alice")
                    .profileImageId(22L)
                    .build()
            );
    }

    @Test
    void updateEntity_shouldReplaceEditableFieldsAndPreserveSecurityAndIdentity() {
        User user = user();
        Set<Role> roles = Set.of(new Role());
        user.setRoles(roles);
        UserRequest request = request();
        request.setUsername("updated");
        request.setDisplayName("Updated name");
        request.setEmail("updated@example.com");
        request.setPhoneNumber("0911111111");
        request.setGender(Gender.OTHER);
        request.setDateOfBirth(birth.plusDays(1));

        converter.updateEntity(request, user);

        assertThat(user)
            .usingRecursiveComparison()
            .isEqualTo(
                User.builder()
                    .id(1L)
                    .username("updated")
                    .displayName("Updated name")
                    .email("updated@example.com")
                    .phoneNumber("0911111111")
                    .gender(Gender.OTHER)
                    .dateOfBirth(birth.plusDays(1))
                    .joinedAt(joined)
                    .accountStatus(AccountStatus.ACTIVE)
                    .profileImage(image(22L))
                    .password("private-hash")
                    .roles(roles)
                    .build()
            );
    }

    @Test
    void updateEntity_shouldPreserveAllFields_whenRequestFieldsAreNull() {
        User user = user();
        UserResponse before = converter.toResponse(user);

        converter.updateEntity(new UserRequest(), user);

        assertThat(converter.toResponse(user)).usingRecursiveComparison().isEqualTo(before);
    }

    private UserRequest request() {
        UserRequest request = userRequest();
        request.setDateOfBirth(birth);
        return request;
    }

    private User user() {
        User user = profileUser();
        user.setGender(Gender.FEMALE);
        user.setDateOfBirth(birth);
        user.setJoinedAt(joined);
        user.setPassword("private-hash");
        return user;
    }

    private UserResponse expectedUser() {
        return UserResponse.builder()
            .id(1L)
            .username("alice")
            .displayName("Alice")
            .email("alice@example.com")
            .phoneNumber("0901234567")
            .accountStatus(AccountStatus.ACTIVE)
            .gender(Gender.FEMALE)
            .dateOfBirth(birth)
            .profileImageId(22L)
            .build();
    }
}
