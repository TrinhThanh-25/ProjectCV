package com.example.demo.media.converter;

import static com.example.demo.testdata.user.UserTestData.user;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.media.dto.request.MediaAssetRequest;
import com.example.demo.media.dto.response.MediaAssetResponse;
import com.example.demo.media.entity.MediaAsset;
import com.example.demo.user.entity.User;
import java.util.List;
import org.junit.jupiter.api.Test;

class MediaAssetConverterTest {

    private final MediaAssetConverter converter = new MediaAssetConverter();

    @Test
    void toEntity_shouldCreateUnassignedAssetForCurrentEmptyRequest() {
        MediaAsset result = converter.toEntity(new MediaAssetRequest());

        assertThat(result.getId()).isNull();
        assertThat(result.getUser()).isNull();
    }

    @Test
    void toResponseList_shouldMapIdentitiesInInputOrder() {
        MediaAsset first = new MediaAsset();
        first.setId(9L);
        MediaAsset second = new MediaAsset();
        second.setId(2L);
        MediaAssetResponse firstExpected = new MediaAssetResponse();
        firstExpected.setId(9L);
        MediaAssetResponse secondExpected = new MediaAssetResponse();
        secondExpected.setId(2L);

        List<MediaAssetResponse> result = converter.toResponseList(List.of(first, second));

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(List.of(firstExpected, secondExpected));
    }

    @Test
    void toResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toResponseList(List.of())).isEmpty();
    }

    @Test
    void updateEntity_shouldPreserveIdentityAndOwnerForCurrentEmptyRequest() {
        MediaAsset asset = new MediaAsset();
        asset.setId(9L);
        User owner = user();
        asset.setUser(owner);

        converter.updateEntity(new MediaAssetRequest(), asset);

        assertThat(asset.getId()).isEqualTo(9L);
        assertThat(asset.getUser()).isSameAs(owner);
    }
}
