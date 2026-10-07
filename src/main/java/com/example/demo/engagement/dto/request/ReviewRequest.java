package com.example.demo.engagement.dto.request;

import java.util.List;
import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Getter
@Setter
public class ReviewRequest {
    @NotNull
    @Min(1)
    @Max(5)
    private Integer rating;
    private String comment;
    private List<String> imageUrls;
}
