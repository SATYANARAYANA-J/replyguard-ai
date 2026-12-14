package com.aireply.dto;

import com.aireply.model.AuditEvent;

import java.time.Instant;
import java.util.List;

public record ResilienceStatusResponse(
        boolean geminiApiKeyConfigured,
        String defaultModel,
        String circuitBreakerState,
        int consecutiveFailures,
        int failureThreshold,
        Instant circuitOpenUntil,
        String lastFailureReason,
        int rateLimitPerMinute,
        int maxInputChars,
        List<AuditEvent> recentAuditEvents
) {}
