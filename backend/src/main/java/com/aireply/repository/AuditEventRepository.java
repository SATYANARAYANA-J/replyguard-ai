package com.aireply.repository;

import com.aireply.model.AuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {
    List<AuditEvent> findTop100ByOrderByCreatedAtDesc();
    List<AuditEvent> findTop100ByProfileIdOrderByCreatedAtDesc(Long profileId);
}
