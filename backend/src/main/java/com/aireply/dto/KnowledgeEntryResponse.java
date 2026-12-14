package com.aireply.dto;

import com.aireply.model.KnowledgeEntry;

import java.time.Instant;

public record KnowledgeEntryResponse(
        Long id,
        Long profileId,
        String title,
        String category,
        String content,
        String keywords,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
    public static KnowledgeEntryResponse from(KnowledgeEntry k) {
        return new KnowledgeEntryResponse(
                k.getId(), k.getProfileId(), k.getTitle(), k.getCategory(),
                k.getContent(), k.getKeywords(), k.isActive(), k.getCreatedAt(), k.getUpdatedAt()
        );
    }
}
