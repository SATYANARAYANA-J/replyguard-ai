package com.aireply.service;

import com.aireply.model.KnowledgeEntry;
import com.aireply.repository.KnowledgeEntryRepository;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class KnowledgeRetrieverService {

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "that", "this", "have", "from", "your", "you",
            "are", "was", "were", "can", "could", "would", "should", "about", "please",
            "help", "hello", "hi", "thanks", "thank", "need", "want", "how", "what", "when"
    );

    private final KnowledgeEntryRepository knowledgeEntryRepository;

    public KnowledgeRetrieverService(KnowledgeEntryRepository knowledgeEntryRepository) {
        this.knowledgeEntryRepository = knowledgeEntryRepository;
    }

    public List<KnowledgeEntry> findRelevantEntries(Long profileId, String subject, String redactedBody, int maxResults) {
        List<KnowledgeEntry> allActive = knowledgeEntryRepository.findByProfileIdAndActiveTrue(profileId);
        if (allActive.isEmpty()) {
            return List.of();
        }

        Set<String> queryTokens = tokenize((subject == null ? "" : subject) + " " + (redactedBody == null ? "" : redactedBody));
        if (queryTokens.isEmpty()) {
            return allActive.stream().limit(maxResults).toList();
        }

        record ScoredEntry(KnowledgeEntry entry, int score) {}

        List<ScoredEntry> scored = new ArrayList<>();
        for (KnowledgeEntry entry : allActive) {
            int score = scoreEntry(entry, queryTokens);
            if (score > 0) {
                scored.add(new ScoredEntry(entry, score));
            }
        }

        scored.sort(Comparator.comparingInt(ScoredEntry::score).reversed()
                .thenComparing(s -> s.entry().getId()));

        if (scored.isEmpty()) {
            // Provide top entries as context fallback so strict grounding still sees available policy titles
            return allActive.stream().limit(Math.min(2, maxResults)).toList();
        }

        return scored.stream()
                .limit(maxResults)
                .map(ScoredEntry::entry)
                .toList();
    }

    private int scoreEntry(KnowledgeEntry entry, Set<String> queryTokens) {
        int score = 0;
        Set<String> titleTokens = tokenize(entry.getTitle());
        Set<String> keywordTokens = tokenize(entry.getKeywords());
        Set<String> categoryTokens = tokenize(entry.getCategory());
        Set<String> contentTokens = tokenize(entry.getContent());

        for (String token : queryTokens) {
            if (keywordTokens.contains(token)) score += 5;
            if (titleTokens.contains(token)) score += 4;
            if (categoryTokens.contains(token)) score += 3;
            if (contentTokens.contains(token)) score += 1;
        }
        return score;
    }

    private Set<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
                .filter(t -> t.length() >= 3)
                .filter(t -> !STOP_WORDS.contains(t))
                .collect(Collectors.toSet());
    }
}
