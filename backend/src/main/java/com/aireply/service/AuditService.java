package com.aireply.service;

import com.aireply.model.AuditEvent;
import com.aireply.repository.AuditEventRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuditService {

    private final AuditEventRepository auditEventRepository;

    public AuditService(AuditEventRepository auditEventRepository) {
        this.auditEventRepository = auditEventRepository;
    }

    public void record(Long profileId, Long ticketId, String eventType, String severity, String message) {
        AuditEvent event = new AuditEvent();
        event.setProfileId(profileId);
        event.setTicketId(ticketId);
        event.setEventType(eventType);
        event.setSeverity(severity);
        event.setMessage(message);
        auditEventRepository.save(event);
    }

    public List<AuditEvent> recentEvents(Long profileId) {
        if (profileId != null) {
            return auditEventRepository.findTop100ByProfileIdOrderByCreatedAtDesc(profileId);
        }
        return auditEventRepository.findTop100ByOrderByCreatedAtDesc();
    }
}
