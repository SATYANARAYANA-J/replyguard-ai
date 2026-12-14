package com.aireply.service;

import com.aireply.dto.*;
import com.aireply.exception.BadRequestException;
import com.aireply.exception.ResourceNotFoundException;
import com.aireply.model.AssistantProfile;
import com.aireply.model.KnowledgeEntry;
import com.aireply.repository.AssistantProfileRepository;
import com.aireply.repository.KnowledgeEntryRepository;
import com.aireply.repository.SupportTicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProfileService {

    private final AssistantProfileRepository profileRepository;
    private final KnowledgeEntryRepository knowledgeRepository;
    private final SupportTicketRepository ticketRepository;
    private final AuditService auditService;

    public ProfileService(
            AssistantProfileRepository profileRepository,
            KnowledgeEntryRepository knowledgeRepository,
            SupportTicketRepository ticketRepository,
            AuditService auditService
    ) {
        this.profileRepository = profileRepository;
        this.knowledgeRepository = knowledgeRepository;
        this.ticketRepository = ticketRepository;
        this.auditService = auditService;
    }

    public List<ProfileResponse> listProfiles() {
        return profileRepository.findAll().stream()
                .map(p -> ProfileResponse.from(p, knowledgeRepository.findByProfileIdOrderByUpdatedAtDesc(p.getId()).size()))
                .toList();
    }

    public ProfileResponse getProfile(Long id) {
        AssistantProfile p = findEntity(id);
        long kbCount = knowledgeRepository.findByProfileIdOrderByUpdatedAtDesc(id).size();
        return ProfileResponse.from(p, kbCount);
    }

    @Transactional
    public ProfileResponse createProfile(ProfileRequest req) {
        if (profileRepository.existsBySlug(req.slug())) {
            throw new BadRequestException("A workspace profile with slug '" + req.slug() + "' already exists.");
        }
        AssistantProfile entity = new AssistantProfile();
        applyRequest(entity, req);
        AssistantProfile saved = profileRepository.save(entity);
        auditService.record(saved.getId(), null, "PROFILE_CREATED", "INFO",
                "Created workspace profile '" + saved.getName() + "' (" + saved.getSlug() + ")");
        return ProfileResponse.from(saved, 0);
    }

    @Transactional
    public ProfileResponse updateProfile(Long id, ProfileRequest req) {
        AssistantProfile entity = findEntity(id);
        if (!entity.getSlug().equals(req.slug()) && profileRepository.existsBySlug(req.slug())) {
            throw new BadRequestException("Another workspace profile already uses slug '" + req.slug() + "'.");
        }
        applyRequest(entity, req);
        AssistantProfile saved = profileRepository.save(entity);
        long kbCount = knowledgeRepository.findByProfileIdOrderByUpdatedAtDesc(id).size();
        auditService.record(saved.getId(), null, "PROFILE_UPDATED", "INFO",
                "Updated workspace configuration for '" + saved.getName() + "'");
        return ProfileResponse.from(saved, kbCount);
    }

    @Transactional
    public void deleteProfile(Long id) {
        AssistantProfile entity = findEntity(id);
        knowledgeRepository.deleteByProfileId(id);
        ticketRepository.deleteByProfileId(id);
        profileRepository.delete(entity);
        auditService.record(null, null, "PROFILE_DELETED", "WARN",
                "Deleted workspace profile '" + entity.getName() + "'");
    }

    public List<KnowledgeEntryResponse> listKnowledge(Long profileId) {
        findEntity(profileId);
        return knowledgeRepository.findByProfileIdOrderByUpdatedAtDesc(profileId).stream()
                .map(KnowledgeEntryResponse::from)
                .toList();
    }

    @Transactional
    public KnowledgeEntryResponse addKnowledge(Long profileId, KnowledgeEntryRequest req) {
        findEntity(profileId);
        KnowledgeEntry entry = new KnowledgeEntry();
        entry.setProfileId(profileId);
        entry.setTitle(req.title().trim());
        entry.setCategory(req.category().trim().toUpperCase());
        entry.setContent(req.content().trim());
        entry.setKeywords(req.keywords() == null ? "" : req.keywords().trim());
        entry.setActive(req.active());
        KnowledgeEntry saved = knowledgeRepository.save(entry);
        auditService.record(profileId, null, "KB_ENTRY_CREATED", "INFO",
                "Added KB entry '" + saved.getTitle() + "'");
        return KnowledgeEntryResponse.from(saved);
    }

    @Transactional
    public KnowledgeEntryResponse updateKnowledge(Long profileId, Long entryId, KnowledgeEntryRequest req) {
        findEntity(profileId);
        KnowledgeEntry entry = knowledgeRepository.findById(entryId)
                .filter(k -> k.getProfileId().equals(profileId))
                .orElseThrow(() -> new ResourceNotFoundException("Knowledge entry not found: " + entryId));
        entry.setTitle(req.title().trim());
        entry.setCategory(req.category().trim().toUpperCase());
        entry.setContent(req.content().trim());
        entry.setKeywords(req.keywords() == null ? "" : req.keywords().trim());
        entry.setActive(req.active());
        KnowledgeEntry saved = knowledgeRepository.save(entry);
        return KnowledgeEntryResponse.from(saved);
    }

    @Transactional
    public void deleteKnowledge(Long profileId, Long entryId) {
        findEntity(profileId);
        KnowledgeEntry entry = knowledgeRepository.findById(entryId)
                .filter(k -> k.getProfileId().equals(profileId))
                .orElseThrow(() -> new ResourceNotFoundException("Knowledge entry not found: " + entryId));
        knowledgeRepository.delete(entry);
    }

    public ProfileBundleDto exportBundle(Long profileId) {
        AssistantProfile p = findEntity(profileId);
        ProfileRequest profileReq = new ProfileRequest(
                p.getName(), p.getSlug(), p.getDomainDescription(), p.getDefaultLanguage(),
                p.getTone(), p.getBrandVoiceGuidelines(), p.getSignature(), p.getModelName(),
                p.getTemperature(), p.getMaxOutputTokens(), p.getConfidenceThreshold(),
                p.getEscalationKeywords(), p.getForbiddenClaims(), p.isAutoSendEnabled(),
                p.isPiiRedactionEnabled(), p.isStrictGroundingRequired(), p.getFallbackTemplate(), p.isActive()
        );
        List<KnowledgeEntryRequest> kbReqs = knowledgeRepository.findByProfileIdOrderByUpdatedAtDesc(profileId).stream()
                .map(k -> new KnowledgeEntryRequest(k.getTitle(), k.getCategory(), k.getContent(), k.getKeywords(), k.isActive()))
                .toList();
        return new ProfileBundleDto(profileReq, kbReqs);
    }

    @Transactional
    public ProfileResponse importBundle(ProfileBundleDto bundle) {
        ProfileRequest req = bundle.profile();
        String slug = req.slug();
        if (profileRepository.existsBySlug(slug)) {
            slug = slug + "-" + (System.currentTimeMillis() % 10000);
        }
        ProfileRequest resolved = new ProfileRequest(
                req.name(), slug, req.domainDescription(), req.defaultLanguage(),
                req.tone(), req.brandVoiceGuidelines(), req.signature(), req.modelName(),
                req.temperature(), req.maxOutputTokens(), req.confidenceThreshold(),
                req.escalationKeywords(), req.forbiddenClaims(), req.autoSendEnabled(),
                req.piiRedactionEnabled(), req.strictGroundingRequired(), req.fallbackTemplate(), req.active()
        );
        ProfileResponse created = createProfile(resolved);
        for (KnowledgeEntryRequest kb : bundle.knowledgeEntries()) {
            addKnowledge(created.id(), kb);
        }
        return getProfile(created.id());
    }

    private AssistantProfile findEntity(Long id) {
        return profileRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Assistant profile not found: " + id));
    }

    private void applyRequest(AssistantProfile entity, ProfileRequest req) {
        entity.setName(req.name().trim());
        entity.setSlug(req.slug().trim().toLowerCase());
        entity.setDomainDescription(req.domainDescription());
        entity.setDefaultLanguage(req.defaultLanguage().trim());
        entity.setTone(req.tone());
        entity.setBrandVoiceGuidelines(req.brandVoiceGuidelines());
        entity.setSignature(req.signature());
        entity.setModelName(req.modelName().trim());
        entity.setTemperature(req.temperature());
        entity.setMaxOutputTokens(req.maxOutputTokens());
        entity.setConfidenceThreshold(req.confidenceThreshold());
        entity.setEscalationKeywords(req.escalationKeywords());
        entity.setForbiddenClaims(req.forbiddenClaims());
        entity.setAutoSendEnabled(req.autoSendEnabled());
        entity.setPiiRedactionEnabled(req.piiRedactionEnabled());
        entity.setStrictGroundingRequired(req.strictGroundingRequired());
        entity.setFallbackTemplate(req.fallbackTemplate());
        entity.setActive(req.active());
    }
}
