package com.kisansetu.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "crop_loss_scheme_recommendations", indexes = {
        @Index(name = "idx_clsr_app", columnList = "application_id")
})
public class CropLossSchemeRecommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "application_id", nullable = false)
    private CropLossApplication application;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "scheme_id")
    private Scheme scheme;

    @Column(name = "scheme_title", nullable = false, length = 220)
    private String schemeTitle;

    @Column(name = "scheme_category", length = 80)
    private String schemeCategory;

    @Column(name = "official_portal_url", length = 300)
    private String officialPortalUrl;

    @Column(name = "eligibility_status", nullable = false, length = 60)
    private String eligibilityStatus = "POTENTIALLY_RELEVANT_VERIFY";

    @Column(name = "eligibility_note", columnDefinition = "TEXT")
    private String eligibilityNote;

    @Column(name = "application_instructions", columnDefinition = "TEXT")
    private String applicationInstructions;

    @Column(name = "required_documents", columnDefinition = "TEXT")
    private String requiredDocuments;

    @Column(name = "admin_note", columnDefinition = "TEXT")
    private String adminNote;

    @Column(name = "recommended_by_admin_id")
    private Long recommendedByAdminId;

    @Column(name = "recommended_by_username", length = 80)
    private String recommendedByUsername;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public CropLossApplication getApplication() { return application; }
    public void setApplication(CropLossApplication application) { this.application = application; }
    public Scheme getScheme() { return scheme; }
    public void setScheme(Scheme scheme) { this.scheme = scheme; }
    public String getSchemeTitle() { return schemeTitle; }
    public void setSchemeTitle(String schemeTitle) { this.schemeTitle = schemeTitle; }
    public String getSchemeCategory() { return schemeCategory; }
    public void setSchemeCategory(String schemeCategory) { this.schemeCategory = schemeCategory; }
    public String getOfficialPortalUrl() { return officialPortalUrl; }
    public void setOfficialPortalUrl(String officialPortalUrl) { this.officialPortalUrl = officialPortalUrl; }
    public String getEligibilityStatus() { return eligibilityStatus; }
    public void setEligibilityStatus(String eligibilityStatus) { this.eligibilityStatus = eligibilityStatus; }
    public String getEligibilityNote() { return eligibilityNote; }
    public void setEligibilityNote(String eligibilityNote) { this.eligibilityNote = eligibilityNote; }
    public String getApplicationInstructions() { return applicationInstructions; }
    public void setApplicationInstructions(String applicationInstructions) { this.applicationInstructions = applicationInstructions; }
    public String getRequiredDocuments() { return requiredDocuments; }
    public void setRequiredDocuments(String requiredDocuments) { this.requiredDocuments = requiredDocuments; }
    public String getAdminNote() { return adminNote; }
    public void setAdminNote(String adminNote) { this.adminNote = adminNote; }
    public Long getRecommendedByAdminId() { return recommendedByAdminId; }
    public void setRecommendedByAdminId(Long recommendedByAdminId) { this.recommendedByAdminId = recommendedByAdminId; }
    public String getRecommendedByUsername() { return recommendedByUsername; }
    public void setRecommendedByUsername(String recommendedByUsername) { this.recommendedByUsername = recommendedByUsername; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
