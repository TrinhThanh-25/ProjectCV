package com.example.demo.engagement.service;

import static com.example.demo.testdata.common.PaginationTestData.page;
import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static com.example.demo.testdata.engagement.EngagementTestData.shopFollow;
import static com.example.demo.testdata.shop.ShopTestData.shop;
import static com.example.demo.testdata.user.UserTestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.converter.UserShopFollowConverter;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.engagement.repository.UserShopFollowRepository;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.service.ShopService;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Mock;

@ExtendWith(MockitoExtension.class)
class UserShopFollowServiceImplTest {

    @Mock
    UserShopFollowRepository userShopFollowRepository;

    @Mock
    UserService userService;

    @Mock
    ShopService shopService;

    @Mock
    UserShopFollowConverter userShopFollowConverter;

    @InjectMocks
    UserShopFollowServiceImpl service;

    @Test
    void getFollowedShops_shouldReturnOnlyActiveFollowedShops() {
        UserShopFollow follow = shopFollow();
        List<Shop> shopsList = List.of(follow.getShop());
        when(userShopFollowRepository.findByUserIdAndShopShopStatus(1L, ShopStatus.ACTIVE, pageable()))
            .thenReturn(page(List.of(follow)));
        List<ShopSummaryResponse> response = List.of(new ShopSummaryResponse());
        when(shopService.getShopSummaries(shopsList)).thenReturn(response);

        assertThat(service.getFollowedShops(1L, pageable()).content()).containsExactlyElementsOf(response);

        verify(userService).getUserEntity(1L);
    }

    @Test
    void followShop_shouldAssociateUserShopAndFollowTime() {
        User owner = user();
        Shop shop = shop();
        when(userService.getUserEntity(1L)).thenReturn(owner);
        when(shopService.getShopEntity(2L)).thenReturn(shop);
        when(userShopFollowRepository.save(any())).thenAnswer(invocation ->
            invocation.getArgument(0)
        );
        service.followShop(1L, 2L);
        ArgumentCaptor<UserShopFollow> captor = ArgumentCaptor.forClass(UserShopFollow.class);

        verify(userShopFollowRepository).save(captor.capture());

        assertThat(captor.getValue().getUser()).isSameAs(owner);
        assertThat(captor.getValue().getShop()).isSameAs(shop);
        assertThat(captor.getValue().getFollowedAt()).isNotNull();
    }

    @Test
    void followShop_shouldRejectDuplicateWithoutSaving() {
        when(userShopFollowRepository.existsByUserIdAndShopId(1L, 2L)).thenReturn(true);

        assertThrows(BusinessConflictException.class, () -> service.followShop(1L, 2L));

        verify(userShopFollowRepository, never()).save(any());
    }

    @Test
    void unfollowShop_shouldRemoveOwnedFollow() {
        UserShopFollow follow = shopFollow();
        when(userShopFollowRepository.findByUserIdAndShopId(1L, 2L)).thenReturn(
            Optional.of(follow)
        );
        service.unfollowShop(1L, 2L);

        verify(userShopFollowRepository).delete(follow);
    }

    @Test
    void unfollowShop_shouldRejectMissingFollow() {
        assertThrows(ResourceNotFoundException.class, () -> service.unfollowShop(1L, 99L));
    }
}
