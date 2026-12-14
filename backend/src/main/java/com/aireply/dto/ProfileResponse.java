package com.aireply.dto;

import com.aireply.model.AssistantProfile;
import com.aireply.model.TonePreset;

import java.time.Instant;

public record ProfileResponse(
        Long id,
        String name,
        String slug,
        String domainDescription,
        String defaultLanguage,
        TonePreset tone,
        String brandVoiceGuidelines,
        String signature,
        String modelName,
        double temperature,
        int maxOutputTokens,
        double confidenceThreshold,
        String escalationKeywords,
        String forbiddenClaims,
        boolean autoSendEnabled,
        boolean piiRedactionEnabled,
        boolean strictGroundingRequired,
        String fallbackTemplate,
        boolean active,
        long knowledgeCount,
        Instant createdAt,
        Instant updatedAt
) {
    public static ProfileResponse from(AssistantProfile p, long knowledgeCount) {
        return new ProfileResponse(
                p.getId(), p.getName(), p.getSlug(), p.getDomainDescription(),
                p.getDefaultLanguage(), p.getTone(), p.getBrandVoiceGuidelines(),
                p.getSignature(), p.getModelName(), p.getTemperature(), p.getMaxOutputTokens(),
                p.getConfidenceThreshold(), p.getEscalationKeywords(), p.getForbiddenClaims(),
                p.isAutoSendEnabled(), p.isPiiRedactionEnabled(), p.isStrictGroundingRequired(),
                p.getFallbackTemplate(), p.isActive(), knowledgeCount,
                p.getCreatedAt(), p.getUpdatedAt()
        );
    }
}
