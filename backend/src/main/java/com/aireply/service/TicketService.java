package com.aireply.service;

import com.aireply.dto.ReviewTicketRequest;
import com.aireply.dto.TicketResponse;
import com.aireply.exception.BadRequestException;
import com.aireply.exception.ResourceNotFoundException;
import com.aireply.model.DecisionStatus;
import com.aireply.model.SupportTicket;
import com.aireply.repository.SupportTicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TicketService {

    private final SupportTicketRepository ticketRepository;
    private final ReplyOrchestratorService orchestratorService;
    private final AuditService auditService;

    public TicketService(
            SupportTicketRepository ticketRepository,
            ReplyOrchestratorService orchestratorService,
            AuditService auditService
    ) {
        this.ticketRepository = ticketRepository;
        this.orchestratorService = orchestratorService;
        this.auditService = auditService;
    }

    public List<TicketResponse> listTickets(Long profileId, DecisionStatus status) {
        List<SupportTicket> list;
        if (profileId != null && status != null) {
            list = ticketRepository.findByProfileIdAndDecisionStatusOrderByCreatedAtDesc(profileId, status);
        } else if (profileId != null) {
            list = ticketRepository.findByProfileIdOrderByCreatedAtDesc(profileId);
        } else {
            list = ticketRepository.findAllByOrderByCreatedAtDesc();
        }
        return list.stream().map(t -> orchestratorService.toResponse(t, false)).toList();
    }

    public TicketResponse getTicket(Long id) {
        SupportTicket t = ticketRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + id));
        return orchestratorService.toResponse(t, false);
    }

    @Transactional
    public TicketResponse reviewTicket(Long id, ReviewTicketRequest req) {
        SupportTicket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + id));

        String action = req.action().trim().toUpperCase();
        String reviewer = (req.reviewedBy() == null || req.reviewedBy().isBlank()) ? "Support Agent" : req.reviewedBy().trim();

        switch (action) {
            case "APPROVE" -> {
                ticket.setDecisionStatus(DecisionStatus.APPROVED_SENT);
                ticket.setFinalSentReply(ticket.getDraftReply());
            }
            case "EDIT_AND_APPROVE" -> {
                if (req.editedReply() == null || req.editedReply().isBlank()) {
                    throw new BadRequestException("Edited reply cannot be blank for EDIT_AND_APPROVE.");
                }
                ticket.setDecisionStatus(DecisionStatus.APPROVED_SENT);
                ticket.setFinalSentReply(req.editedReply().trim());
            }
            case "ESCALATE" -> ticket.setDecisionStatus(DecisionStatus.ESCALATED);
            case "REJECT" -> ticket.setDecisionStatus(DecisionStatus.REJECTED);
            default -> throw new BadRequestException("Unsupported review action: " + req.action());
        }

        ticket.setReviewedBy(reviewer);
        ticket.setReviewNotes(req.reviewNotes());

        SupportTicket saved = ticketRepository.save(ticket);
        auditService.record(saved.getProfileId(), saved.getId(), "HUMAN_REVIEW_" + action, "INFO",
                "Ticket #" + saved.getId() + " reviewed by " + reviewer + " -> " + saved.getDecisionStatus());

        return orchestratorService.toResponse(saved, false);
    }
}
