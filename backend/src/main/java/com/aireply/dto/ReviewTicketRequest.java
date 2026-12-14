package com.aireply.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReviewTicketRequest(
        @NotBlank String action, // APPROVE, EDIT_AND_APPROVE, ESCALATE, REJECT
        @Size(max = 8000) String editedReply,
        @Size(max = 120) String reviewedBy,
        @Size(max = 1000) String reviewNotes
) {}
