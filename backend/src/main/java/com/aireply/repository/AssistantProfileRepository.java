package com.aireply.repository;

import com.aireply.model.AssistantProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AssistantProfileRepository extends JpaRepository<AssistantProfile, Long> {
    Optional<AssistantProfile> findBySlug(String slug);
    boolean existsBySlug(String slug);
}
