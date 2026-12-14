package com.aireply.dto;

import com.aireply.model.TonePreset;
import jakarta.validation.constraints.*;

public record ProfileRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 120) @Pattern(regexp = "^[a-z0-9-]+$", message = "Slug must contain lowercase letters, digits, or hyphens") String slug,
        @Size(max = 2000) String domainDescription,
        @NotBlank @Size(max = 40) String defaultLanguage,
        @NotNull TonePreset tone,
        @Size(max = 2000) String brandVoiceGuidelines,
        @Size(max = 1000) String signature,
        @NotBlank @Size(max = 80) String modelName,
        @DecimalMin("0.0") @DecimalMax("1.0") double temperature,
        @Min(100) @Max(4096) int maxOutputTokens,
        @DecimalMin("0.0") @DecimalMax("1.0") double confidenceThreshold,
        @Size(max = 2000) String escalationKeywords,
        @Size(max = 2000) String forbiddenClaims,
        boolean autoSendEnabled,
        boolean piiRedactionEnabled,
        boolean strictGroundingRequired,
        @Size(max = 2000) String fallbackTemplate,
        boolean active
) {}
