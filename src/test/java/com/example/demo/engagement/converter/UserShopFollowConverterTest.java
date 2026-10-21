package com.example.demo.engagement.converter;

import static com.example.demo.testdata.common.TimeTestData.EVENT_TIME;
import static com.example.demo.testdata.engagement.EngagementTestData.shopFollow;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import org.junit.jupiter.api.Test;

class UserShopFollowConverterTest {

    private final UserShopFollowConverter converter = new UserShopFollowConverter();

    @Test
    void toResponse_shouldMapAllFollowFieldsAndSuppliedShopSummary() {
        UserShopFollow follow = shopFollow();
        follow.setId(9L);
        ShopSummaryResponse summary = ShopSummaryResponse.builder()
            .id(2L)
            .shopName("Demo shop")
            .build();

        UserShopFollowResponse result = converter.toResponse(follow, summary);

        assertThat(result.getId()).isEqualTo(9L);
        assertThat(result.getUserId()).isEqualTo(1L);
        assertThat(result.getShopId()).isEqualTo(2L);
        assertThat(result.getFollowedAt()).isEqualTo(EVENT_TIME);
        assertThat(result.getShop()).isSameAs(summary);
    }

    @Test
    void toResponse_shouldPreserveNulls_whenAssociationsAreMissing() {
        UserShopFollowResponse result = converter.toResponse(new UserShopFollow(), null);

        assertThat(result.getId()).isNull();
        assertThat(result.getFollowedAt()).isNull();
        assertThat(result.getUserId()).isNull();
        assertThat(result.getShopId()).isNull();
        assertThat(result.getShop()).isNull();
    }
}
