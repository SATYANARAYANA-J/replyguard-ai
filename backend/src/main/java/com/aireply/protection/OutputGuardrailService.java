package com.aireply.protection;

import com.aireply.dto.ProtectionCheckTrace;
import com.aireply.model.AssistantProfile;
import com.aireply.model.DecisionStatus;
import com.aireply.model.FailureFlag;
import com.aireply.model.SentimentType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

@Service
public class OutputGuardrailService {

    public record ParsedAiOutput(
            String reply,
            String category,
            SentimentType sentiment,
            double confidence,
            List<Long> citedKbIds,
            boolean escalationNeeded,
            String escalationReason,
            boolean schemaRepaired,
            boolean valid
    ) {}

    public record GuardrailEvaluation(
            String finalDraftReply,
            String category,
            SentimentType sentiment,
            double confidence,
            List<Long> validCitedKbIds,
            DecisionStatus decisionStatus,
            List<FailureFlag> failureFlags,
            List<ProtectionCheckTrace> traces
    ) {}

    private static final List<Pattern> BUILTIN_UNSAFE_CLAIM_PATTERNS = List.of(
            Pattern.compile("(?i)\\b(100%|fully)\\s+guaranteed\\s+(refund|payout|compensation)\\b"),
            Pattern.compile("(?i)\\bwe\\s+(admit|accept)\\s+legal\\s+liability\\b"),
            Pattern.compile("(?i)\\bthis\\s+is\\s+binding\\s+legal\\s+advice\\b"),
            Pattern.compile("(?i)\\bsend\\s+your\\s+(password|pin|cvv|full\\s+card)\\b")
    );

    private final ObjectMapper objectMapper;

    public OutputGuardrailService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ParsedAiOutput parseAndValidateSchema(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return new ParsedAiOutput("", "GENERAL", SentimentType.NEUTRAL, 0.0, List.of(), true, "Empty AI response", false, false);
        }

        String trimmed = rawText.trim();
        boolean repaired = false;

        // Strip markdown code fences or prose wrapping if present
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            int firstBrace = trimmed.indexOf('{');
            int lastBrace = trimmed.lastIndexOf('}');
            if (firstBrace >= 0 && lastBrace > firstBrace) {
                trimmed = trimmed.substring(firstBrace, lastBrace + 1);
                repaired = true;
            }
        }

        try {
            JsonNode root = objectMapper.readTree(trimmed);
            if (!root.isObject()) {
                return new ParsedAiOutput("", "GENERAL", SentimentType.NEUTRAL, 0.0, List.of(), true, "JSON root is not an object", repaired, false);
            }

            String reply = textOrEmpty(root, "reply");
            if (reply.isBlank()) {
                return new ParsedAiOutput("", "GENERAL", SentimentType.NEUTRAL, 0.0, List.of(), true, "Missing 'reply' field", repaired, false);
            }

            String category = textOrEmpty(root, "category");
            if (category.isBlank()) {
                category = "GENERAL";
                repaired = true;
            }

            SentimentType sentiment = parseSentiment(textOrEmpty(root, "sentiment"));
            double confidence = root.has("confidence") && root.get("confidence").isNumber()
                    ? clamp(root.get("confidence").asDouble())
                    : 0.5;
            if (!root.has("confidence") || !root.get("confidence").isNumber()) {
                repaired = true;
            }

            List<Long> citedIds = new ArrayList<>();
            if (root.has("citedKbIds") && root.get("citedKbIds").isArray()) {
                for (JsonNode n : root.get("citedKbIds")) {
                    if (n.canConvertToLong()) {
                        citedIds.add(n.asLong());
                    }
                }
            }

            boolean escalationNeeded = root.has("escalationNeeded") && root.get("escalationNeeded").asBoolean(false);
            String escalationReason = textOrEmpty(root, "escalationReason");

            return new ParsedAiOutput(reply, category.toUpperCase(Locale.ROOT), sentiment, confidence, citedIds, escalationNeeded, escalationReason, repaired, true);
        } catch (Exception ex) {
            return new ParsedAiOutput("", "GENERAL", SentimentType.NEUTRAL, 0.0, List.of(), true, "Malformed JSON output", repaired, false);
        }
    }

    public GuardrailEvaluation evaluate(
            AssistantProfile profile,
            String customerSubject,
            String redactedBody,
            ParsedAiOutput aiOutput,
            Set<Long> providedKbIds,
            boolean usedFallback,
            List<FailureFlag> upstreamFlags,
            List<ProtectionCheckTrace> upstreamTraces
    ) {
        List<FailureFlag> flags = new ArrayList<>(upstreamFlags);
        List<ProtectionCheckTrace> traces = new ArrayList<>(upstreamTraces);

        String draft = aiOutput.reply() == null ? "" : aiOutput.reply().trim();
        double confidence = clamp(aiOutput.confidence());
        boolean forceEscalate = aiOutput.escalationNeeded();

        if (aiOutput.schemaRepaired() && !flags.contains(FailureFlag.SCHEMA_REPAIRED)) {
            flags.add(FailureFlag.SCHEMA_REPAIRED);
            traces.add(new ProtectionCheckTrace("Schema Validation", "WARN", "Extracted JSON object from wrapped AI text."));
        } else if (aiOutput.valid() && !usedFallback) {
            traces.add(new ProtectionCheckTrace("Schema Validation", "PASS", "Strict JSON schema validated."));
        }

        // 1. Filter cited KB IDs against actually provided KB IDs (prevents hallucinated citations)
        List<Long> validCitations = aiOutput.citedKbIds().stream()
                .filter(providedKbIds::contains)
                .distinct()
                .toList();
        boolean hadHallucinatedCitation = aiOutput.citedKbIds().size() > validCitations.size();
        if (hadHallucinatedCitation) {
            confidence = Math.min(confidence, 0.55);
            traces.add(new ProtectionCheckTrace("Citation Verification", "WARN", "Stripped unverified KB ID(s) not present in prompt context."));
        }

        // 2. Grounding check
        if (!usedFallback && profile.isStrictGroundingRequired() && !providedKbIds.isEmpty() && validCitations.isEmpty()) {
            if (!flags.contains(FailureFlag.UNGROUNDED_REPLY)) {
                flags.add(FailureFlag.UNGROUNDED_REPLY);
            }
            confidence = Math.min(confidence, 0.55);
            traces.add(new ProtectionCheckTrace("Knowledge Grounding", "TRIGGERED", "Strict grounding enabled, but AI draft did not cite any matched KB article."));
        } else {
            traces.add(new ProtectionCheckTrace("Knowledge Grounding", "PASS",
                    validCitations.isEmpty() ? "No KB articles required or fallback used." : "Grounded in KB ID(s): " + validCitations));
        }

        // 3. Escalation keywords check on customer message
        List<String> matchedEscalations = matchCsvKeywords(customerSubject + " " + redactedBody, profile.getEscalationKeywords());
        if (!matchedEscalations.isEmpty()) {
            if (!flags.contains(FailureFlag.ESCALATION_KEYWORD_MATCH)) {
                flags.add(FailureFlag.ESCALATION_KEYWORD_MATCH);
            }
            forceEscalate = true;
            traces.add(new ProtectionCheckTrace("Escalation Policy", "TRIGGERED",
                    "Matched configured escalation keyword(s): " + String.join(", ", matchedEscalations)));
        } else if (aiOutput.escalationNeeded()) {
            traces.add(new ProtectionCheckTrace("Escalation Policy", "TRIGGERED",
                    "AI flagged escalation needed: " + (aiOutput.escalationReason().isBlank() ? "Sensitive/complex request" : aiOutput.escalationReason())));
        } else {
            traces.add(new ProtectionCheckTrace("Escalation Policy", "PASS", "No escalation keywords detected."));
        }

        // 4. Forbidden claims & unsafe promise check on generated reply
        String draftToCheck = draft;
        List<String> matchedForbidden = matchCsvKeywords(draftToCheck, profile.getForbiddenClaims());
        boolean builtinUnsafe = BUILTIN_UNSAFE_CLAIM_PATTERNS.stream().anyMatch(p -> p.matcher(draftToCheck).find());
        if (!matchedForbidden.isEmpty() || builtinUnsafe) {
            if (!flags.contains(FailureFlag.FORBIDDEN_CLAIM_BLOCKED)) {
                flags.add(FailureFlag.FORBIDDEN_CLAIM_BLOCKED);
            }
            forceEscalate = true;
            confidence = Math.min(confidence, 0.40);
            String reason = !matchedForbidden.isEmpty()
                    ? "Blocked forbidden claim(s): " + String.join(", ", matchedForbidden)
                    : "Blocked unsafe policy/security promise in generated draft.";
            traces.add(new ProtectionCheckTrace("Forbidden Claim Guardrail", "TRIGGERED", reason));
            draft = buildQuarantinedReply(profile);
        } else {
            traces.add(new ProtectionCheckTrace("Forbidden Claim Guardrail", "PASS", "No forbidden claims or unsafe promises detected in draft."));
        }

        // 5. Confidence threshold gate
        if (confidence < profile.getConfidenceThreshold()) {
            if (!flags.contains(FailureFlag.LOW_CONFIDENCE)) {
                flags.add(FailureFlag.LOW_CONFIDENCE);
            }
            traces.add(new ProtectionCheckTrace("Confidence Gate", "TRIGGERED",
                    String.format(Locale.ROOT, "Score %.2f is below threshold %.2f.", confidence, profile.getConfidenceThreshold())));
        } else {
            traces.add(new ProtectionCheckTrace("Confidence Gate", "PASS",
                    String.format(Locale.ROOT, "Score %.2f meets threshold %.2f.", confidence, profile.getConfidenceThreshold())));
        }

        // 6. Human-in-the-loop Decision Routing
        DecisionStatus decisionStatus;
        boolean hasPromptInjection = flags.contains(FailureFlag.PROMPT_INJECTION_DETECTED);
        boolean hasForbiddenClaim = flags.contains(FailureFlag.FORBIDDEN_CLAIM_BLOCKED);
        boolean hasPii = flags.contains(FailureFlag.PII_REDACTED);
        boolean hasUngroundedOrLowConf = flags.contains(FailureFlag.UNGROUNDED_REPLY) || flags.contains(FailureFlag.LOW_CONFIDENCE);

        if (hasPromptInjection || hasForbiddenClaim || forceEscalate) {
            decisionStatus = DecisionStatus.ESCALATED;
        } else if (usedFallback) {
            decisionStatus = DecisionStatus.FALLBACK_USED;
        } else if (hasUngroundedOrLowConf || hasPii) {
            decisionStatus = DecisionStatus.NEEDS_HUMAN_REVIEW;
        } else if (profile.isAutoSendEnabled() && flags.isEmpty()) {
            decisionStatus = DecisionStatus.APPROVED_SENT;
        } else {
            decisionStatus = DecisionStatus.DRAFT_READY;
        }

        traces.add(new ProtectionCheckTrace("Human-in-the-Loop Gate",
                decisionStatus == DecisionStatus.APPROVED_SENT ? "PASS" : "WARN",
                "Routed to status " + decisionStatus + (profile.isAutoSendEnabled() ? " (auto-send enabled)" : " (draft-only mode)")));

        return new GuardrailEvaluation(
                appendSignatureIfNeeded(draft, profile.getSignature()),
                aiOutput.category(),
                aiOutput.sentiment(),
                confidence,
                validCitations,
                decisionStatus,
                flags,
                traces
        );
    }

    private String buildQuarantinedReply(AssistantProfile profile) {
        String base = (profile.getFallbackTemplate() != null && !profile.getFallbackTemplate().isBlank())
                ? profile.getFallbackTemplate().trim()
                : "Thank you for contacting " + profile.getName() + ". Your request requires review by a support specialist, and our team will follow up with you shortly.";
        return "[QUARANTINED BY GUARDRAIL - HUMAN EDIT REQUIRED]\n\n" + base;
    }

    private String appendSignatureIfNeeded(String draft, String signature) {
        if (signature == null || signature.isBlank()) {
            return draft;
        }
        String trimmedSig = signature.trim();
        if (draft.contains(trimmedSig)) {
            return draft;
        }
        return draft + "\n\n" + trimmedSig;
    }

    private List<String> matchCsvKeywords(String text, String csv) {
        if (text == null || text.isBlank() || csv == null || csv.isBlank()) {
            return List.of();
        }
        String lower = text.toLowerCase(Locale.ROOT);
        List<String> hits = new ArrayList<>();
        for (String raw : csv.split(",")) {
            String kw = raw.trim().toLowerCase(Locale.ROOT);
            if (!kw.isEmpty() && lower.contains(kw)) {
                hits.add(raw.trim());
            }
        }
        return hits;
    }

    private SentimentType parseSentiment(String s) {
        if (s == null || s.isBlank()) return SentimentType.NEUTRAL;
        try {
            return SentimentType.valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return SentimentType.NEUTRAL;
        }
    }

    private String textOrEmpty(JsonNode node, String field) {
        return node.has(field) && !node.get(field).isNull() ? node.get(field).asText("") : "";
    }

    private double clamp(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return 0.0;
        return Math.max(0.0, Math.min(1.0, value));
    }
}
