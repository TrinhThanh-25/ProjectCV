package com.example.demo.media.service;

import static com.example.demo.testdata.media.MediaTestData.ownedMediaAsset;
import static com.example.demo.testdata.user.UserTestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.media.converter.MediaAssetConverter;
import com.example.demo.media.dto.request.MediaAssetRequest;
import com.example.demo.media.dto.response.MediaAssetResponse;
import com.example.demo.media.entity.MediaAsset;
import com.example.demo.media.repository.MediaAssetRepository;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MediaServiceImplTest {

    @Mock
    MediaAssetRepository mediaAssetRepository;

    @Mock
    UserService userService;

    @Mock
    MediaAssetConverter mediaAssetConverter;

    @InjectMocks
    MediaServiceImpl service;

    @Test
    void createMediaAsset_shouldAssociateAuthenticatedOwner() {
        User owner = user();
        MediaAsset asset = new MediaAsset();
        MediaAssetRequest request = new MediaAssetRequest();
        when(userService.getUserEntity(1L)).thenReturn(owner);
        when(mediaAssetConverter.toEntity(request)).thenReturn(asset);
        when(mediaAssetRepository.save(asset)).thenReturn(asset);
        service.createMediaAsset(1L, request);

        assertThat(asset.getUser()).isSameAs(owner);

        verify(mediaAssetConverter).toResponse(asset);
    }

    @Test
    void getMediaAsset_shouldReturnExistingPublicAsset() {
        MediaAsset asset = ownedMediaAsset();
        asset.setId(9L);
        when(mediaAssetRepository.findById(9L)).thenReturn(Optional.of(asset));
        MediaAssetResponse response = new MediaAssetResponse();
        when(mediaAssetConverter.toResponse(asset)).thenReturn(response);

        assertThat(service.getMediaAsset(9L)).isSameAs(response);
    }

    @Test
    void getMediaAsset_shouldRejectMissingAsset() {
        assertThrows(ResourceNotFoundException.class, () -> service.getMediaAsset(99L));
    }

    @Test
    void updateMediaAsset_shouldUpdateOnlyOwnedAsset() {
        MediaAsset asset = ownedMediaAsset();
        asset.setId(9L);
        MediaAssetRequest request = new MediaAssetRequest();
        when(mediaAssetRepository.findByUserIdAndId(1L, 9L)).thenReturn(Optional.of(asset));
        when(mediaAssetRepository.save(asset)).thenReturn(asset);
        service.updateMediaAsset(1L, 9L, request);

        verify(mediaAssetConverter).updateEntity(request, asset);
        verify(mediaAssetConverter).toResponse(asset);
    }

    @Test
    void updateMediaAsset_shouldRejectForeignAssetWithoutMutation() {
        assertThrows(ResourceNotFoundException.class, () ->
            service.updateMediaAsset(1L, 99L, new MediaAssetRequest())
        );

        verifyNoInteractions(mediaAssetConverter);
        verify(mediaAssetRepository, never()).save(any());
        verify(mediaAssetRepository, never()).delete(any());
    }

    @Test
    void deleteMediaAsset_shouldRejectForeignAssetWithoutMutation() {
        assertThrows(ResourceNotFoundException.class, () -> service.deleteMediaAsset(1L, 99L));

        verifyNoInteractions(mediaAssetConverter);
        verify(mediaAssetRepository, never()).save(any());
        verify(mediaAssetRepository, never()).delete(any());
    }

    @Test
    void deleteMediaAsset_shouldDeleteOwnedAsset() {
        MediaAsset asset = ownedMediaAsset();
        asset.setId(9L);
        when(mediaAssetRepository.findByUserIdAndId(1L, 9L)).thenReturn(Optional.of(asset));
        service.deleteMediaAsset(1L, 9L);

        verify(mediaAssetRepository).delete(asset);
    }
}
