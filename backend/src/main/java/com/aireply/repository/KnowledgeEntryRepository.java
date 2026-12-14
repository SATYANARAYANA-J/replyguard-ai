package com.aireply.repository;

import com.aireply.model.KnowledgeEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface KnowledgeEntryRepository extends JpaRepository<KnowledgeEntry, Long> {
    List<KnowledgeEntry> findByProfileIdOrderByUpdatedAtDesc(Long profileId);
    List<KnowledgeEntry> findByProfileIdAndActiveTrue(Long profileId);
    void deleteByProfileId(Long profileId);
}
