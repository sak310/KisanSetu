package com.kisansetu.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;

import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "farmer_crop_alerts")
public class FarmerCropAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @Column(name = "current_crop_id")
    private Long currentCropId;

    @Column(name = "crop_name", length = 80)
    private String cropName;

    @Column(name = "alert_type", nullable = false, length = 40)
    private String alertType;

    @Column(nullable = false, length = 20)
    private String severity = "INFO";

    @Column(name = "title_en", nullable = false, length = 200)
    private String titleEn;

    @Column(name = "title_mr", length = 250)
    private String titleMr;

    @Column(name = "title_hi", length = 250)
    private String titleHi;

    @Column(name = "reason_en", nullable = false, length = 500)
    private String reasonEn;

    @Column(name = "reason_mr", length = 600)
    private String reasonMr;

    @Column(name = "reason_hi", length = 600)
    private String reasonHi;

    @Column(name = "alert_date", nullable = false)
    private LocalDate alertDate;

    @Column(nullable = false)
    private Boolean resolved = false;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public Long getCurrentCropId() { return currentCropId; }
    public void setCurrentCropId(Long currentCropId) { this.currentCropId = currentCropId; }
    public String getCropName() { return cropName; }
    public void setCropName(String cropName) { this.cropName = cropName; }
    public String getAlertType() { return alertType; }
    public void setAlertType(String alertType) { this.alertType = alertType; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getTitleEn() { return titleEn; }
    public void setTitleEn(String titleEn) { this.titleEn = titleEn; }
    public String getTitleMr() { return titleMr; }
    public void setTitleMr(String titleMr) { this.titleMr = titleMr; }
    public String getTitleHi() { return titleHi; }
    public void setTitleHi(String titleHi) { this.titleHi = titleHi; }
    public String getReasonEn() { return reasonEn; }
    public void setReasonEn(String reasonEn) { this.reasonEn = reasonEn; }
    public String getReasonMr() { return reasonMr; }
    public void setReasonMr(String reasonMr) { this.reasonMr = reasonMr; }
    public String getReasonHi() { return reasonHi; }
    public void setReasonHi(String reasonHi) { this.reasonHi = reasonHi; }
    public LocalDate getAlertDate() { return alertDate; }
    public void setAlertDate(LocalDate alertDate) { this.alertDate = alertDate; }
    public Boolean getResolved() { return resolved; }
    public void setResolved(Boolean resolved) { this.resolved = resolved; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
