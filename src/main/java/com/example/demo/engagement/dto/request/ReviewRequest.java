package com.example.demo.engagement.dto.request;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
public class ReviewRequest {
    private Integer rating;
    private String comment;
    private LocalDateTime createdAt;
}
