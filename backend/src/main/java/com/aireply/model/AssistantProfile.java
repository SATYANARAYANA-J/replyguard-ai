package com.aireply.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "assistant_profiles")
public class AssistantProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, unique = true, length = 120)
    private String slug;

    @Column(columnDefinition = "TEXT")
    private String domainDescription;

    @Column(nullable = false, length = 40)
    private String defaultLanguage = "English";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private TonePreset tone = TonePreset.PROFESSIONAL;

    @Column(columnDefinition = "TEXT")
    private String brandVoiceGuidelines;

    @Column(columnDefinition = "TEXT")
    private String signature;

    @Column(nullable = false, length = 80)
    private String modelName = "gemini-2.5-flash";

    @Column(nullable = false)
    private double temperature = 0.2;

    @Column(nullable = false)
    private int maxOutputTokens = 700;

    @Column(nullable = false)
    private double confidenceThreshold = 0.72;

    @Column(columnDefinition = "TEXT")
    private String escalationKeywords;

    @Column(columnDefinition = "TEXT")
    private String forbiddenClaims;

    @Column(nullable = false)
    private boolean autoSendEnabled = false;

    @Column(nullable = false)
    private boolean piiRedactionEnabled = true;

    @Column(nullable = false)
    private boolean strictGroundingRequired = true;

    @Column(columnDefinition = "TEXT")
    private String fallbackTemplate;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }

    public String getDomainDescription() { return domainDescription; }
    public void setDomainDescription(String domainDescription) { this.domainDescription = domainDescription; }

    public String getDefaultLanguage() { return defaultLanguage; }
    public void setDefaultLanguage(String defaultLanguage) { this.defaultLanguage = defaultLanguage; }

    public TonePreset getTone() { return tone; }
    public void setTone(TonePreset tone) { this.tone = tone; }

    public String getBrandVoiceGuidelines() { return brandVoiceGuidelines; }
    public void setBrandVoiceGuidelines(String brandVoiceGuidelines) { this.brandVoiceGuidelines = brandVoiceGuidelines; }

    public String getSignature() { return signature; }
    public void setSignature(String signature) { this.signature = signature; }

    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }

    public double getTemperature() { return temperature; }
    public void setTemperature(double temperature) { this.temperature = temperature; }

    public int getMaxOutputTokens() { return maxOutputTokens; }
    public void setMaxOutputTokens(int maxOutputTokens) { this.maxOutputTokens = maxOutputTokens; }

    public double getConfidenceThreshold() { return confidenceThreshold; }
    public void setConfidenceThreshold(double confidenceThreshold) { this.confidenceThreshold = confidenceThreshold; }

    public String getEscalationKeywords() { return escalationKeywords; }
    public void setEscalationKeywords(String escalationKeywords) { this.escalationKeywords = escalationKeywords; }

    public String getForbiddenClaims() { return forbiddenClaims; }
    public void setForbiddenClaims(String forbiddenClaims) { this.forbiddenClaims = forbiddenClaims; }

    public boolean isAutoSendEnabled() { return autoSendEnabled; }
    public void setAutoSendEnabled(boolean autoSendEnabled) { this.autoSendEnabled = autoSendEnabled; }

    public boolean isPiiRedactionEnabled() { return piiRedactionEnabled; }
    public void setPiiRedactionEnabled(boolean piiRedactionEnabled) { this.piiRedactionEnabled = piiRedactionEnabled; }

    public boolean isStrictGroundingRequired() { return strictGroundingRequired; }
    public void setStrictGroundingRequired(boolean strictGroundingRequired) { this.strictGroundingRequired = strictGroundingRequired; }

    public String getFallbackTemplate() { return fallbackTemplate; }
    public void setFallbackTemplate(String fallbackTemplate) { this.fallbackTemplate = fallbackTemplate; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
