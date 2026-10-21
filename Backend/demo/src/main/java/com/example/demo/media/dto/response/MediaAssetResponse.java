package com.example.demo.media.dto.response;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MediaAssetResponse {

    private Long id;
    private String url;
    private String thumbnailUrl;
    private String originalFilename;
    private String contentType;
    private Long sizeBytes;
    private Integer width;
    private Integer height;
    private LocalDateTime createdAt;
}
