package com.example.demo.user.converter;

import static com.example.demo.testdata.user.UserTestData.profileUser;
import static com.example.demo.testdata.user.UserTestData.userRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.UserProfileResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.dto.response.UserSummaryResponse;
import com.example.demo.user.entity.Role;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.Gender;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class UserConverterTest {

    private final UserConverter converter = new UserConverter();

    private final LocalDateTime birth = LocalDateTime.of(2000, 1, 2, 0, 0);

    private final LocalDateTime joined = LocalDateTime.of(2025, 1, 2, 10, 30);

    @Test
    void toEntity_shouldMapRequestWithoutAssigningSecurityOrGeneratedFields() {
        User result = converter.toEntity(request());

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                User.builder()
                    .username("alice")
                    .displayName("Alice")
                    .email("alice@example.com")
                    .phoneNumber("0901234567")
                    .gender(Gender.FEMALE)
                    .dateOfBirth(birth)
                    .build()
            );
    }

    @Test
    void toResponseList_shouldMapAllFieldsInInputOrder() {
        User second = User.builder().id(2L).username("bob").build();

        List<UserResponse> result = converter.toResponseList(List.of(user(), second));

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(expectedUser(), UserResponse.builder().id(2L).username("bob").build())
            );
    }

    @Test
    void toResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toResponseList(List.of())).isEmpty();
    }

    @Test
    void toSummaryResponseList_shouldMapAllFieldsInInputOrder() {
        User second = User.builder().id(2L).username("bob").build();

        List<UserSummaryResponse> result = converter.toSummaryResponseList(List.of(user(), second));

        assertThat(result)
            .extracting("id", "username", "displayName", "profileImageUrl")
            .containsExactly(
                tuple(1L, "alice", "Alice", "https://example.com/avatar.png"),
                tuple(2L, "bob", null, null)
            );
    }

    @Test
    void toSummaryResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toSummaryResponseList(List.of())).isEmpty();
    }

    @Test
    void toProfileResponse_shouldMapAllProfileFieldsAndSuppliedStatistics() {
        UserProfileResponse result = converter.toProfileResponse(user(), 3L, 8L, 4.5);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                UserProfileResponse.builder()
                    .username("alice")
                    .profileImageUrl("https://example.com/avatar.png")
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
                    .profileImageUrl("https://example.com/avatar.png")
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
                    .profileImageUrl("https://example.com/avatar.png")
                    .password("private-hash")
                    .roles(roles)
                    .build()
            );
    }

    @Test
    void updateEntity_shouldPreserveUsernameAndClearOtherNullableFields_whenUsernameIsOmitted() {
        User user = user();

        converter.updateEntity(new UserRequest(), user);

        assertThat(user.getUsername()).isEqualTo("alice");
        assertThat(user.getDisplayName()).isNull();
        assertThat(user.getEmail()).isNull();
        assertThat(user.getPhoneNumber()).isNull();
        assertThat(user.getGender()).isNull();
        assertThat(user.getDateOfBirth()).isNull();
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
            .profileImageUrl("https://example.com/avatar.png")
            .build();
    }
}
