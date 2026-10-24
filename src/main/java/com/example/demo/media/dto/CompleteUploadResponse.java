package com.example.demo.media.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CompleteUploadResponse {

    private Long id;
    String finalUrl;
}
