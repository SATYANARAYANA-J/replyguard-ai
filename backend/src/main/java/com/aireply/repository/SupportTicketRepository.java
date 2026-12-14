package com.aireply.repository;

import com.aireply.model.DecisionStatus;
import com.aireply.model.SupportTicket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {
    List<SupportTicket> findByProfileIdOrderByCreatedAtDesc(Long profileId);
    List<SupportTicket> findByProfileIdAndDecisionStatusOrderByCreatedAtDesc(Long profileId, DecisionStatus decisionStatus);
    List<SupportTicket> findAllByOrderByCreatedAtDesc();
    Optional<SupportTicket> findByProfileIdAndIdempotencyKey(Long profileId, String idempotencyKey);
    void deleteByProfileId(Long profileId);
}
