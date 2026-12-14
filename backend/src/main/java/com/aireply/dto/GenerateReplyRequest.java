package com.aireply.dto;

import com.aireply.model.ChannelType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GenerateReplyRequest(
        @NotNull Long profileId,
        @Size(max = 128) String idempotencyKey,
        @NotBlank @Size(max = 120) String senderName,
        @NotBlank @Email @Size(max = 180) String senderEmail,
        ChannelType channel,
        @NotBlank @Size(max = 250) String subject,
        @NotBlank @Size(max = 20000) String body,
        // Optional transient test controls (never persisted)
        String overrideApiKey,
        String simulateFailureMode
) {}
