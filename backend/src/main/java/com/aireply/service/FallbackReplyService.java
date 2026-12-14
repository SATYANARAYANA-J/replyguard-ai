package com.aireply.service;

import com.aireply.model.AssistantProfile;
import com.aireply.model.KnowledgeEntry;
import com.aireply.model.SentimentType;
import com.aireply.protection.OutputGuardrailService.ParsedAiOutput;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class FallbackReplyService {

    public ParsedAiOutput buildDeterministicFallback(
            AssistantProfile profile,
            String senderName,
            String subject,
            String redactedBody,
            List<KnowledgeEntry> matchedKb,
            String reason
    ) {
        String safeName = (senderName == null || senderName.isBlank()) ? "Customer" : senderName.trim();
        SentimentType sentiment = inferSentiment(subject + " " + redactedBody);

        StringBuilder reply = new StringBuilder();
        reply.append("Hi ").append(safeName).append(",\n\n");

        if (!matchedKb.isEmpty()) {
            KnowledgeEntry top = matchedKb.get(0);
            reply.append("Thank you for reaching out to ").append(profile.getName())
                    .append(". Based on our ").append(top.getTitle()).append(" guidelines:\n\n")
                    .append(top.getContent().trim()).append("\n\n");
            if (profile.getFallbackTemplate() != null && !profile.getFallbackTemplate().isBlank()) {
                reply.append(profile.getFallbackTemplate().trim());
            } else {
                reply.append("A support specialist will also review this ticket to confirm everything is resolved for you.");
            }
            return new ParsedAiOutput(
                    reply.toString(),
                    top.getCategory(),
                    sentiment,
                    0.58,
                    List.of(top.getId()),
                    sentiment == SentimentType.URGENT,
                    reason,
                    false,
                    true
            );
        }

        if (profile.getFallbackTemplate() != null && !profile.getFallbackTemplate().isBlank()) {
            reply.append(profile.getFallbackTemplate().trim());
        } else {
            reply.append("Thank you for contacting ").append(profile.getName())
                    .append(". We have received your message regarding \"").append(subject)
                    .append("\" and routed it to a support specialist for review.");
        }

        return new ParsedAiOutput(
                reply.toString(),
                "GENERAL",
                sentiment,
                0.45,
                List.of(),
                true,
                reason,
                false,
                true
        );
    }

    private SentimentType inferSentiment(String text) {
        String lower = text == null ? "" : text.toLowerCase(Locale.ROOT);
        if (lower.contains("urgent") || lower.contains("immediately") || lower.contains("outage") || lower.contains("down")) {
            return SentimentType.URGENT;
        }
        if (lower.contains("angry") || lower.contains("unacceptable") || lower.contains("terrible") || lower.contains("frustrated")) {
            return SentimentType.FRUSTRATED;
        }
        if (lower.contains("thank") || lower.contains("love") || lower.contains("great")) {
            return SentimentType.POSITIVE;
        }
        return SentimentType.NEUTRAL;
    }
}
