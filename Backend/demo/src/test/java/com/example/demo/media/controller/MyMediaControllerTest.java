package com.example.demo.media.controller;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.config.ControllerTestSupport;
import com.example.demo.media.dto.request.MediaAssetRequest;
import com.example.demo.media.dto.response.MediaAssetResponse;
import com.example.demo.media.service.MediaService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(MyMediaController.class)
class MyMediaControllerTest extends ControllerTestSupport {

    @MockitoBean
    MediaService mediaService;

    @Test
    void createMediaAsset_shouldReturnOkForAuthenticatedUser() throws Exception {
        MediaAssetRequest request = new MediaAssetRequest();
        MediaAssetResponse response = new MediaAssetResponse();
        response.setId(9L);
        when(mediaService.createMediaAsset(eq(1L), any(MediaAssetRequest.class))).thenReturn(
            response
        );
        mvc.perform(
            post("/api/me/media")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(9));

        verify(mediaService).createMediaAsset(eq(1L), any(MediaAssetRequest.class));
    }

    @Test
    void createMediaAsset_shouldReturnBadRequest_whenRequestJsonIsInvalid() throws Exception {
        mvc.perform(
            post("/api/me/media").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{")
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(mediaService);
    }

    @Test
    void updateMediaAsset_shouldReturnOkForAuthenticatedUser() throws Exception {
        MediaAssetRequest request = new MediaAssetRequest();
        MediaAssetResponse response = new MediaAssetResponse();
        response.setId(9L);
        when(
            mediaService.updateMediaAsset(eq(1L), eq(9L), any(MediaAssetRequest.class))
        ).thenReturn(response);
        mvc.perform(
            put("/api/me/media/9")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(9));

        verify(mediaService).updateMediaAsset(eq(1L), eq(9L), any(MediaAssetRequest.class));
    }

    @Test
    void deleteMediaAsset_shouldReturnNoContent_whenAssetIsOwnedByUser() throws Exception {
        mvc.perform(delete("/api/me/media/9").with(csrf())).andExpect(status().isNoContent());

        verify(mediaService).deleteMediaAsset(1L, 9L);
    }
}
