package com.aireply.controller;

import com.aireply.dto.GenerateReplyRequest;
import com.aireply.dto.ReviewTicketRequest;
import com.aireply.dto.TicketResponse;
import com.aireply.model.DecisionStatus;
import com.aireply.service.ReplyOrchestratorService;
import com.aireply.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;
    private final ReplyOrchestratorService orchestratorService;

    public TicketController(TicketService ticketService, ReplyOrchestratorService orchestratorService) {
        this.ticketService = ticketService;
        this.orchestratorService = orchestratorService;
    }

    @GetMapping
    public List<TicketResponse> listTickets(
            @RequestParam(required = false) Long profileId,
            @RequestParam(required = false) DecisionStatus status
    ) {
        return ticketService.listTickets(profileId, status);
    }

    @GetMapping("/{id}")
    public TicketResponse getTicket(@PathVariable Long id) {
        return ticketService.getTicket(id);
    }

    @PostMapping("/generate")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketResponse generateReply(@Valid @RequestBody GenerateReplyRequest request) {
        return orchestratorService.generateReply(request);
    }

    @PostMapping("/{id}/review")
    public TicketResponse reviewTicket(@PathVariable Long id, @Valid @RequestBody ReviewTicketRequest request) {
        return ticketService.reviewTicket(id, request);
    }
}
