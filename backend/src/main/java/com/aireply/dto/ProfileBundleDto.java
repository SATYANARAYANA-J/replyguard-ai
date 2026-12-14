package com.aireply.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record ProfileBundleDto(
        @NotNull @Valid ProfileRequest profile,
        @NotNull @Valid List<KnowledgeEntryRequest> knowledgeEntries
) {}
