package com.example.demo.engagement.dto.request;

import com.example.demo.common.validation.FilterParameters;

import jakarta.validation.constraints.*;

import lombok.Data;

import java.time.LocalDate;
import java.util.*;

@Data
public class ReviewFilter {
    private Set<@Min(1) @Max(5) Integer> rating = new LinkedHashSet<>();
    @Positive private Long variantId;
    private Boolean hasImages;
    private Boolean hasComment;

    @org.springframework.format.annotation.DateTimeFormat(
            iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
    private LocalDate createdFrom;

    @org.springframework.format.annotation.DateTimeFormat(
            iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
    private LocalDate createdTo;

    public void validate() {
        FilterParameters.dates(createdFrom, createdTo);
    }
}
