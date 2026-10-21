package com.example.demo.media.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ControllerTestSupport;
import com.example.demo.media.dto.response.MediaAssetResponse;
import com.example.demo.media.service.MediaService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(MediaController.class)
class MediaControllerTest extends ControllerTestSupport {

    @MockitoBean
    MediaService mediaService;

    @Test
    void getMediaAsset_shouldReturnOkWithPublicAsset() throws Exception {
        MediaAssetResponse asset = new MediaAssetResponse();
        asset.setId(9L);
        when(mediaService.getMediaAsset(9L)).thenReturn(asset);
        mvc.perform(get("/api/media/9"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(9));
    }

    @Test
    void getMediaAsset_shouldReturnNotFound_whenAssetDoesNotExist() throws Exception {
        when(mediaService.getMediaAsset(9L)).thenThrow(new ResourceNotFoundException("Media"));
        mvc.perform(get("/api/media/9"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Media"));
    }
}
