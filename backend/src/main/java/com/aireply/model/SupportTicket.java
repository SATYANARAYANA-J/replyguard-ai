package com.aireply.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "support_tickets", uniqueConstraints = {
        @UniqueConstraint(name = "uk_ticket_profile_idempotency", columnNames = {"profile_id", "idempotency_key"})
})
public class SupportTicket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false)
    private Long profileId;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(nullable = false, length = 120)
    private String senderName;

    @Column(nullable = false, length = 180)
    private String senderEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ChannelType channel = ChannelType.EMAIL;

    @Column(nullable = false, length = 250)
    private String subject;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String originalBody;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String redactedBody;

    @Column(columnDefinition = "TEXT")
    private String draftReply;

    @Column(columnDefinition = "TEXT")
    private String finalSentReply;

    @Column(length = 80)
    private String detectedCategory;

    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private SentimentType sentiment = SentimentType.NEUTRAL;

    @Column(nullable = false)
    private double confidenceScore = 0.0;

    @Column(length = 500)
    private String citedKnowledgeIds;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private DecisionStatus decisionStatus = DecisionStatus.NEEDS_HUMAN_REVIEW;

    @Column(columnDefinition = "TEXT")
    private String failureFlagsJson;

    @Column(columnDefinition = "TEXT")
    private String protectionTraceJson;

    @Column(length = 60)
    private String providerUsed;

    @Column(nullable = false)
    private long latencyMs = 0L;

    @Column(length = 120)
    private String reviewedBy;

    @Column(columnDefinition = "TEXT")
    private String reviewNotes;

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

    public Long getProfileId() { return profileId; }
    public void setProfileId(Long profileId) { this.profileId = profileId; }

    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }

    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }

    public String getSenderEmail() { return senderEmail; }
    public void setSenderEmail(String senderEmail) { this.senderEmail = senderEmail; }

    public ChannelType getChannel() { return channel; }
    public void setChannel(ChannelType channel) { this.channel = channel; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getOriginalBody() { return originalBody; }
    public void setOriginalBody(String originalBody) { this.originalBody = originalBody; }

    public String getRedactedBody() { return redactedBody; }
    public void setRedactedBody(String redactedBody) { this.redactedBody = redactedBody; }

    public String getDraftReply() { return draftReply; }
    public void setDraftReply(String draftReply) { this.draftReply = draftReply; }

    public String getFinalSentReply() { return finalSentReply; }
    public void setFinalSentReply(String finalSentReply) { this.finalSentReply = finalSentReply; }

    public String getDetectedCategory() { return detectedCategory; }
    public void setDetectedCategory(String detectedCategory) { this.detectedCategory = detectedCategory; }

    public SentimentType getSentiment() { return sentiment; }
    public void setSentiment(SentimentType sentiment) { this.sentiment = sentiment; }

    public double getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(double confidenceScore) { this.confidenceScore = confidenceScore; }

    public String getCitedKnowledgeIds() { return citedKnowledgeIds; }
    public void setCitedKnowledgeIds(String citedKnowledgeIds) { this.citedKnowledgeIds = citedKnowledgeIds; }

    public DecisionStatus getDecisionStatus() { return decisionStatus; }
    public void setDecisionStatus(DecisionStatus decisionStatus) { this.decisionStatus = decisionStatus; }

    public String getFailureFlagsJson() { return failureFlagsJson; }
    public void setFailureFlagsJson(String failureFlagsJson) { this.failureFlagsJson = failureFlagsJson; }

    public String getProtectionTraceJson() { return protectionTraceJson; }
    public void setProtectionTraceJson(String protectionTraceJson) { this.protectionTraceJson = protectionTraceJson; }

    public String getProviderUsed() { return providerUsed; }
    public void setProviderUsed(String providerUsed) { this.providerUsed = providerUsed; }

    public long getLatencyMs() { return latencyMs; }
    public void setLatencyMs(long latencyMs) { this.latencyMs = latencyMs; }

    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }

    public String getReviewNotes() { return reviewNotes; }
    public void setReviewNotes(String reviewNotes) { this.reviewNotes = reviewNotes; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
