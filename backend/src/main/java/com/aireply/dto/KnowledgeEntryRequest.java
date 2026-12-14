package com.aireply.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record KnowledgeEntryRequest(
        @NotBlank @Size(max = 180) String title,
        @NotBlank @Size(max = 60) String category,
        @NotBlank @Size(max = 5000) String content,
        @Size(max = 500) String keywords,
        boolean active
) {}
