package com.example.demo.user.service;

import static com.example.demo.testdata.user.UserTestData.activeUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.demo.engagement.service.ReviewStatisticsService;
import com.example.demo.engagement.service.UserShopFollowStatisticsService;
import com.example.demo.media.service.ImageReferenceService;
import com.example.demo.shop.service.ShopService;
import com.example.demo.user.converter.UserConverter;
import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.UserRepository;
import com.example.demo.user.service.impl.UserServiceImpl;
import com.example.demo.user.validator.UserValidator;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserOptimisticUpdateTest {
    @Mock UserRepository repository;
    @Mock UserValidator validator;
    @Mock UserConverter converter;
    @Mock ShopService shopService;
    @Mock UserShopFollowStatisticsService follows;
    @Mock ReviewStatisticsService reviews;
    @Mock PasswordEncoder encoder;
    @Mock RoleService roleService;
    @Mock ImageReferenceService images;
    @InjectMocks UserServiceImpl service;

    @Test
    void updateUser_shouldReturnUpdatedProfileWithoutPessimisticRead() {
        User user = existingUser();
        UserRequest request = new UserRequest();
        request.setDisplayName("Updated");
        UserResponse response = new UserResponse();
        when(repository.save(user)).thenReturn(user);
        when(converter.toResponse(user)).thenReturn(response);

        assertThat(service.updateUser(user.getId(), request)).isSameAs(response);

        verify(converter).updateEntity(request, user);
        verify(repository, never()).findForUpdateById(any());
    }

    @Test
    void updateUser_shouldPropagateOptimisticConflictWithoutRetry() {
        User user = existingUser();
        ObjectOptimisticLockingFailureException conflict = conflict(user);
        when(repository.save(user)).thenThrow(conflict);

        assertThatThrownBy(() -> service.updateUser(user.getId(), new UserRequest()))
            .isSameAs(conflict);

        verify(repository).findById(user.getId());
        verify(repository).save(user);
        verify(repository, never()).findForUpdateById(any());
        verify(converter, never()).toResponse(any());
    }

    @Test
    void changePassword_shouldValidateAndEncodeWithoutPessimisticRead() {
        User user = existingUser();
        when(encoder.encode("new-password")).thenReturn("new-hash");

        service.changePassword(user.getId(), "old-password", "new-password");

        verify(validator).validatePasswordChange(user, "old-password", "new-password");
        assertThat(user.getPassword()).isEqualTo("new-hash");
        verify(repository).save(user);
        verify(repository, never()).findForUpdateById(any());
    }

    @Test
    void changePassword_shouldPropagateOptimisticConflictWithoutRetry() {
        User user = existingUser();
        when(encoder.encode("new-password")).thenReturn("new-hash");
        ObjectOptimisticLockingFailureException conflict = conflict(user);
        when(repository.save(user)).thenThrow(conflict);

        assertThatThrownBy(() -> service.changePassword(user.getId(), "old-password", "new-password"))
            .isSameAs(conflict);

        verify(repository).findById(user.getId());
        verify(repository).save(user);
        verify(encoder).encode("new-password");
        verify(repository, never()).findForUpdateById(any());
    }

    private User existingUser() {
        User user = activeUser();
        when(repository.findById(user.getId())).thenReturn(Optional.of(user));
        return user;
    }

    private ObjectOptimisticLockingFailureException conflict(User user) {
        return new ObjectOptimisticLockingFailureException(User.class, user.getId());
    }
}
