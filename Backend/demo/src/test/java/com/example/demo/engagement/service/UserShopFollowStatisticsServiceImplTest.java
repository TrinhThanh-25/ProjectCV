package com.example.demo.engagement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.demo.engagement.repository.UserShopFollowRepository;
import com.example.demo.shop.enums.ShopStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserShopFollowStatisticsServiceImplTest {

    @Mock
    UserShopFollowRepository userShopFollowRepository;

    @InjectMocks
    UserShopFollowStatisticsServiceImpl service;

    @Test
    void getShopFollowerCount_shouldReturnFollowerCount() {
        when(userShopFollowRepository.countByShopId(2L)).thenReturn(8L);

        assertThat(service.getShopFollowerCount(2L)).isEqualTo(8L);
    }

    @Test
    void getActiveShopFollowingCount_shouldReturnActiveFollowingCount() {
        when(
            userShopFollowRepository.countByUserIdAndShopShopStatus(1L, ShopStatus.ACTIVE)
        ).thenReturn(3L);

        assertThat(service.getActiveShopFollowingCount(1L)).isEqualTo(3L);
    }

    @Test
    void isFollowing_shouldReturnFalse_whenUserIsAnonymous() {
        assertThat(service.isFollowing(null, 2L)).isFalse();

        verifyNoInteractions(userShopFollowRepository);
    }

    @Test
    void isFollowing_shouldReturnExistingFollowState() {
        when(userShopFollowRepository.existsByUserIdAndShopId(1L, 2L)).thenReturn(true);

        assertThat(service.isFollowing(1L, 2L)).isTrue();
    }
}
