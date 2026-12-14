package com.aireply.service;

import com.aireply.dto.GenerateReplyRequest;
import com.aireply.dto.ProtectionCheckTrace;
import com.aireply.dto.TicketResponse;
import com.aireply.exception.BadRequestException;
import com.aireply.exception.RateLimitExceededException;
import com.aireply.exception.ResourceNotFoundException;
import com.aireply.model.*;
import com.aireply.protection.*;
import com.aireply.protection.InputSanitizerService.SanitizationResult;
import com.aireply.protection.OutputGuardrailService.GuardrailEvaluation;
import com.aireply.protection.OutputGuardrailService.ParsedAiOutput;
import com.aireply.protection.PiiRedactionService.RedactionResult;
import com.aireply.repository.AssistantProfileRepository;
import com.aireply.repository.SupportTicketRepository;
import com.aireply.service.GeminiClientService.GeminiCallResult;
import com.aireply.service.PromptBuilderService.BuiltPrompt;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReplyOrchestratorService {

    private final AssistantProfileRepository profileRepository;
    private final SupportTicketRepository ticketRepository;
    private final RateLimiterService rateLimiterService;
    private final InputSanitizerService inputSanitizerService;
    private final PiiRedactionService piiRedactionService;
    private final KnowledgeRetrieverService knowledgeRetrieverService;
    private final PromptBuilderService promptBuilderService;
    private final GeminiClientService geminiClientService;
    private final FallbackReplyService fallbackReplyService;
    private final OutputGuardrailService outputGuardrailService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public ReplyOrchestratorService(
            AssistantProfileRepository profileRepository,
            SupportTicketRepository ticketRepository,
            RateLimiterService rateLimiterService,
            InputSanitizerService inputSanitizerService,
            PiiRedactionService piiRedactionService,
            KnowledgeRetrieverService knowledgeRetrieverService,
            PromptBuilderService promptBuilderService,
            GeminiClientService geminiClientService,
            FallbackReplyService fallbackReplyService,
            OutputGuardrailService outputGuardrailService,
            AuditService auditService,
            ObjectMapper objectMapper
    ) {
        this.profileRepository = profileRepository;
        this.ticketRepository = ticketRepository;
        this.rateLimiterService = rateLimiterService;
        this.inputSanitizerService = inputSanitizerService;
        this.piiRedactionService = piiRedactionService;
        this.knowledgeRetrieverService = knowledgeRetrieverService;
        this.promptBuilderService = promptBuilderService;
        this.geminiClientService = geminiClientService;
        this.fallbackReplyService = fallbackReplyService;
        this.outputGuardrailService = outputGuardrailService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public TicketResponse generateReply(GenerateReplyRequest req) {
        long startNs = System.nanoTime();

        AssistantProfile profile = profileRepository.findById(req.profileId())
                .orElseThrow(() -> new ResourceNotFoundException("Assistant profile not found: " + req.profileId()));

        if (!profile.isActive()) {
            throw new BadRequestException("Assistant profile '" + profile.getName() + "' is currently disabled.");
        }

        // 1. Idempotency check
        String idempotencyKey = resolveIdempotencyKey(req);
        Optional<SupportTicket> existing = ticketRepository.findByProfileIdAndIdempotencyKey(profile.getId(), idempotencyKey);
        if (existing.isPresent()) {
            SupportTicket cached = existing.get();
            auditService.record(profile.getId(), cached.getId(), "DUPLICATE_IDEMPOTENCY_HIT", "INFO",
                    "Returned cached ticket #" + cached.getId() + " for idempotencyKey=" + idempotencyKey);
            return toResponse(cached, true);
        }

        // 2. Per-profile rate limiting
        if (!rateLimiterService.tryAcquire(profile.getId())) {
            auditService.record(profile.getId(), null, "RATE_LIMITED", "WARN",
                    "Rate limit exceeded for profile '" + profile.getSlug() + "'");
            throw new RateLimitExceededException("Rate limit exceeded for workspace '" + profile.getName() + "'. Please wait before sending more AI requests.");
        }

        List<FailureFlag> upstreamFlags = new ArrayList<>();
        List<ProtectionCheckTrace> upstreamTraces = new ArrayList<>();

        upstreamTraces.add(new ProtectionCheckTrace("Idempotency & Rate Limit", "PASS",
                "Unique key accepted (" + idempotencyKey.substring(0, Math.min(12, idempotencyKey.length())) + "...), within rate quota."));

        // 3. Input sanitization & prompt-injection detection
        SanitizationResult sanitized = inputSanitizerService.sanitize(req.subject(), req.body());
        if (sanitized.truncated()) {
            upstreamFlags.add(FailureFlag.INPUT_TRUNCATED);
            upstreamTraces.add(new ProtectionCheckTrace("Input Length Cap", "WARN", "Customer message exceeded max length and was safely truncated."));
        } else {
            upstreamTraces.add(new ProtectionCheckTrace("Input Length Cap", "PASS", "Input within safe character budget."));
        }

        if (sanitized.promptInjectionDetected()) {
            upstreamFlags.add(FailureFlag.PROMPT_INJECTION_DETECTED);
            upstreamTraces.add(new ProtectionCheckTrace("Prompt Injection Shield", "TRIGGERED",
                    "Detected suspicious instruction-override pattern(s): " + String.join(", ", sanitized.matchedPatterns())));
        } else {
            upstreamTraces.add(new ProtectionCheckTrace("Prompt Injection Shield", "PASS", "No instruction-override patterns detected."));
        }

        // 4. PII detection & redaction
        RedactionResult pii = piiRedactionService.redact(sanitized.sanitizedSubject(), sanitized.sanitizedBody(), profile.isPiiRedactionEnabled());
        if (pii.redactionCount() > 0) {
            upstreamFlags.add(FailureFlag.PII_REDACTED);
            upstreamTraces.add(new ProtectionCheckTrace("PII Redaction", "TRIGGERED",
                    "Masked " + pii.redactionCount() + " sensitive item(s) before LLM call: " + String.join(", ", pii.detectedTypes())));
        } else {
            upstreamTraces.add(new ProtectionCheckTrace("PII Redaction", "PASS",
                    profile.isPiiRedactionEnabled() ? "No sensitive PII tokens detected." : "PII redaction disabled on profile."));
        }

        // 5. Retrieve relevant Knowledge Base entries
        List<KnowledgeEntry> matchedKb = knowledgeRetrieverService.findRelevantEntries(
                profile.getId(), pii.redactedSubject(), pii.redactedBody(), 4);
        Set<Long> providedKbIds = matchedKb.stream().map(KnowledgeEntry::getId).collect(Collectors.toSet());

        // 6. Build prompt & invoke Gemini (or safe fallback)
        BuiltPrompt prompt = promptBuilderService.build(
                profile,
                matchedKb,
                req.senderName(),
                req.channel() != null ? req.channel() : ChannelType.EMAIL,
                pii.redactedSubject(),
                pii.redactedBody()
        );

        boolean usedFallback = false;
        String providerUsed = "GEMINI_LIVE";
        ParsedAiOutput parsedOutput;

        GeminiCallResult geminiResult = geminiClientService.generateStructuredReply(
                profile, prompt, req.overrideApiKey(), req.simulateFailureMode());

        if (geminiResult.circuitTrippedNow()) {
            auditService.record(profile.getId(), null, "CIRCUIT_BREAKER_TRIPPED", "ERROR",
                    "Gemini circuit breaker opened due to consecutive failures: " + geminiResult.failureReason());
        }

        if (!geminiResult.success()) {
            usedFallback = true;
            providerUsed = "RULE_BASED_FALLBACK";
            if (geminiResult.noApiKey()) {
                upstreamFlags.add(FailureFlag.NO_API_KEY_FALLBACK);
                upstreamTraces.add(new ProtectionCheckTrace("Gemini Availability", "WARN",
                        "No GEMINI_API_KEY configured; routed cleanly to deterministic KB fallback."));
            } else if (geminiResult.circuitOpen()) {
                upstreamFlags.add(FailureFlag.CIRCUIT_BREAKER_OPEN);
                upstreamTraces.add(new ProtectionCheckTrace("Circuit Breaker", "TRIGGERED",
                        "Circuit breaker OPEN; skipped Gemini call and used deterministic fallback."));
            } else {
                upstreamFlags.add(FailureFlag.GEMINI_TIMEOUT_OR_ERROR);
                upstreamTraces.add(new ProtectionCheckTrace("Gemini Resilience", "TRIGGERED",
                        "Gemini failed after bounded retries (" + geminiResult.failureReason() + "); used deterministic fallback."));
            }
            parsedOutput = fallbackReplyService.buildDeterministicFallback(
                    profile, req.senderName(), pii.redactedSubject(), pii.redactedBody(), matchedKb, geminiResult.failureReason());
        } else {
            upstreamTraces.add(new ProtectionCheckTrace("Gemini Availability", "PASS",
                    "Model " + profile.getModelName() + " responded within timeout."));
            parsedOutput = outputGuardrailService.parseAndValidateSchema(geminiResult.rawText());
            if (!parsedOutput.valid()) {
                usedFallback = true;
                providerUsed = "RULE_BASED_FALLBACK";
                upstreamFlags.add(FailureFlag.SCHEMA_VALIDATION_FAILED);
                upstreamTraces.add(new ProtectionCheckTrace("Schema Validation", "TRIGGERED",
                        "AI output failed strict JSON schema validation (" + parsedOutput.escalationReason() + "); switched to safe fallback."));
                parsedOutput = fallbackReplyService.buildDeterministicFallback(
                        profile, req.senderName(), pii.redactedSubject(), pii.redactedBody(), matchedKb, "Schema validation failure");
            }
        }

        // 7. Post-generation guardrails (citations, grounding, escalation, forbidden claims, confidence, HITL routing)
        GuardrailEvaluation eval = outputGuardrailService.evaluate(
                profile,
                pii.redactedSubject(),
                pii.redactedBody(),
                parsedOutput,
                providedKbIds,
                usedFallback,
                upstreamFlags,
                upstreamTraces
        );

        long latencyMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);

        // 8. Persist ticket
        SupportTicket ticket = new SupportTicket();
        ticket.setProfileId(profile.getId());
        ticket.setIdempotencyKey(idempotencyKey);
        ticket.setSenderName(req.senderName().trim());
        ticket.setSenderEmail(req.senderEmail().trim());
        ticket.setChannel(req.channel() != null ? req.channel() : ChannelType.EMAIL);
        ticket.setSubject(sanitized.sanitizedSubject());
        ticket.setOriginalBody(req.body());
        ticket.setRedactedBody(pii.redactedBody());
        ticket.setDraftReply(eval.finalDraftReply());
        if (eval.decisionStatus() == DecisionStatus.APPROVED_SENT) {
            ticket.setFinalSentReply(eval.finalDraftReply());
            ticket.setReviewedBy("AUTO_POLICY");
        }
        ticket.setDetectedCategory(eval.category());
        ticket.setSentiment(eval.sentiment());
        ticket.setConfidenceScore(eval.confidence());
        ticket.setCitedKnowledgeIds(eval.validCitedKbIds().stream().map(String::valueOf).collect(Collectors.joining(",")));
        ticket.setDecisionStatus(eval.decisionStatus());
        ticket.setFailureFlagsJson(writeJson(eval.failureFlags()));
        ticket.setProtectionTraceJson(writeJson(eval.traces()));
        ticket.setProviderUsed(providerUsed);
        ticket.setLatencyMs(latencyMs);

        SupportTicket saved = ticketRepository.save(ticket);

        String severity = eval.failureFlags().isEmpty() ? "INFO"
                : (eval.decisionStatus() == DecisionStatus.ESCALATED ? "ERROR" : "WARN");
        auditService.record(profile.getId(), saved.getId(), "REPLY_GENERATED", severity,
                "Ticket #" + saved.getId() + " status=" + saved.getDecisionStatus()
                        + ", provider=" + providerUsed
                        + ", confidence=" + String.format(Locale.ROOT, "%.2f", eval.confidence())
                        + ", flags=" + eval.failureFlags());

        return toResponse(saved, false);
    }

    public TicketResponse toResponse(SupportTicket t, boolean idempotentReplay) {
        List<Long> citedIds = parseCitedIds(t.getCitedKnowledgeIds());
        List<FailureFlag> flags = readJsonList(t.getFailureFlagsJson(), new TypeReference<>() {});
        List<ProtectionCheckTrace> traces = readJsonList(t.getProtectionTraceJson(), new TypeReference<>() {});

        return new TicketResponse(
                t.getId(),
                t.getProfileId(),
                t.getIdempotencyKey(),
                t.getSenderName(),
                t.getSenderEmail(),
                t.getChannel(),
                t.getSubject(),
                t.getOriginalBody(),
                t.getRedactedBody(),
                t.getDraftReply(),
                t.getFinalSentReply(),
                t.getDetectedCategory(),
                t.getSentiment(),
                t.getConfidenceScore(),
                citedIds,
                t.getDecisionStatus(),
                flags,
                traces,
                t.getProviderUsed(),
                t.getLatencyMs(),
                idempotentReplay,
                t.getReviewedBy(),
                t.getReviewNotes(),
                t.getCreatedAt(),
                t.getUpdatedAt()
        );
    }

    private String resolveIdempotencyKey(GenerateReplyRequest req) {
        if (req.idempotencyKey() != null && !req.idempotencyKey().isBlank()) {
            return req.idempotencyKey().trim();
        }
        String raw = req.profileId() + "|" + req.senderEmail().trim().toLowerCase(Locale.ROOT)
                + "|" + req.subject().trim() + "|" + req.body().trim();
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < 16; i++) {
                hex.append(String.format("%02x", digest[i]));
            }
            return "auto-" + hex;
        } catch (Exception e) {
            return "auto-" + UUID.randomUUID();
        }
    }

    private List<Long> parseCitedIds(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        List<Long> ids = new ArrayList<>();
        for (String part : csv.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                try {
                    ids.add(Long.parseLong(trimmed));
                } catch (NumberFormatException ignored) {}
            }
        }
        return ids;
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }

    private <T> List<T> readJsonList(String json, TypeReference<List<T>> typeRef) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (Exception e) {
            return List.of();
        }
    }
}
