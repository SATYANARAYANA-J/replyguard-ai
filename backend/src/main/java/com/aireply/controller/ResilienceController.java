package com.aireply.controller;

import com.aireply.config.GeminiProperties;
import com.aireply.config.ProtectionProperties;
import com.aireply.dto.ResilienceStatusResponse;
import com.aireply.protection.CircuitBreakerService;
import com.aireply.service.AuditService;
import com.aireply.service.GeminiClientService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/resilience")
public class ResilienceController {

    private final GeminiClientService geminiClientService;
    private final GeminiProperties geminiProperties;
    private final ProtectionProperties protectionProperties;
    private final CircuitBreakerService circuitBreakerService;
    private final AuditService auditService;

    public ResilienceController(
            GeminiClientService geminiClientService,
            GeminiProperties geminiProperties,
            ProtectionProperties protectionProperties,
            CircuitBreakerService circuitBreakerService,
            AuditService auditService
    ) {
        this.geminiClientService = geminiClientService;
        this.geminiProperties = geminiProperties;
        this.protectionProperties = protectionProperties;
        this.circuitBreakerService = circuitBreakerService;
        this.auditService = auditService;
    }

    @GetMapping("/status")
    public ResilienceStatusResponse getStatus(@RequestParam(required = false) Long profileId) {
        return new ResilienceStatusResponse(
                geminiClientService.isConfiguredKeyPresent(),
                geminiProperties.getDefaultModel(),
                circuitBreakerService.getState().name(),
                circuitBreakerService.getConsecutiveFailures(),
                geminiProperties.getCircuitBreakerFailureThreshold(),
                circuitBreakerService.getOpenUntil(),
                circuitBreakerService.getLastFailureReason(),
                protectionProperties.getRateLimitPerMinute(),
                protectionProperties.getMaxInputChars(),
                auditService.recentEvents(profileId)
        );
    }

    @PostMapping("/circuit-breaker/reset")
    public ResilienceStatusResponse resetCircuitBreaker(@RequestParam(required = false) Long profileId) {
        circuitBreakerService.reset();
        auditService.record(profileId, null, "CIRCUIT_BREAKER_RESET", "INFO",
                "Circuit breaker manually reset to CLOSED.");
        return getStatus(profileId);
    }
}
