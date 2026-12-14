package com.aireply.dto;

import com.aireply.model.ChannelType;
import com.aireply.model.DecisionStatus;
import com.aireply.model.FailureFlag;
import com.aireply.model.SentimentType;

import java.time.Instant;
import java.util.List;

public record TicketResponse(
        Long id,
        Long profileId,
        String idempotencyKey,
        String senderName,
        String senderEmail,
        ChannelType channel,
        String subject,
        String originalBody,
        String redactedBody,
        String draftReply,
        String finalSentReply,
        String detectedCategory,
        SentimentType sentiment,
        double confidenceScore,
        List<Long> citedKnowledgeIds,
        DecisionStatus decisionStatus,
        List<FailureFlag> failureFlags,
        List<ProtectionCheckTrace> protectionTrace,
        String providerUsed,
        long latencyMs,
        boolean idempotentReplay,
        String reviewedBy,
        String reviewNotes,
        Instant createdAt,
        Instant updatedAt
) {}
