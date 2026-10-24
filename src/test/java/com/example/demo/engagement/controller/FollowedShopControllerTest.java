package com.example.demo.engagement.controller;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static com.example.demo.testdata.common.PaginationTestData.pageResponse;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.config.ControllerTestSupport;
import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.engagement.service.UserShopFollowService;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(FollowedShopController.class)
class FollowedShopControllerTest extends ControllerTestSupport {

    @MockitoBean
    UserShopFollowService userShopFollowService;

    @Test
    void getFollowedShops_shouldReturnOkForAuthenticatedUser() throws Exception {
        ShopSummaryResponse response = new ShopSummaryResponse();
        response.setId(2L);
        when(userShopFollowService.getFollowedShops(1L, pageable("followedAt"))).thenReturn(pageResponse(List.of(response)));
        mvc.perform(get("/api/me/followed-shops"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(2));

        verify(userShopFollowService).getFollowedShops(1L, pageable("followedAt"));
    }

    @Test
    void followShop_shouldReturnOkForAuthenticatedUser() throws Exception {
        UserShopFollowResponse response = new UserShopFollowResponse();
        response.setUserId(1L);
        response.setShopId(2L);
        when(userShopFollowService.followShop(1L, 2L)).thenReturn(response);
        mvc.perform(post("/api/me/followed-shops/2").with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.userId").value(1))
            .andExpect(jsonPath("$.shopId").value(2));

        verify(userShopFollowService).followShop(1L, 2L);
    }

    @Test
    void followShop_shouldReturnConflict_whenShopIsAlreadyFollowed() throws Exception {
        when(userShopFollowService.followShop(1L, 2L)).thenThrow(
            new BusinessConflictException("Duplicate")
        );
        mvc.perform(post("/api/me/followed-shops/2").with(csrf()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Duplicate"));
    }

    @Test
    void unfollowShop_shouldReturnNoContent() throws Exception {
        mvc.perform(delete("/api/me/followed-shops/2").with(csrf())).andExpect(
            status().isNoContent()
        );

        verify(userShopFollowService).unfollowShop(1L, 2L);
    }
}
