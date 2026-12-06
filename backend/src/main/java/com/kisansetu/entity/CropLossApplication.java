package com.kisansetu.entity;

import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "crop_loss_applications")
public class CropLossApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @Column(name = "reference_no", nullable = false, unique = true, length = 60)
    private String referenceNo;

    @Column(name = "crop_name", nullable = false, length = 80)
    private String cropName;

    @Column(name = "cause_of_loss", nullable = false, length = 100)
    private String causeOfLoss;

    @Column(name = "calamity_date", nullable = false)
    private LocalDate calamityDate;

    @Column(name = "affected_area", nullable = false)
    private Double affectedArea;

    @Column(name = "loss_percentage", nullable = false)
    private Integer lossPercentage;

    @Column(name = "expected_compensation")
    private Double expectedCompensation;

    @Column(nullable = false, length = 40)
    private String status = "UNDER_REVIEW";

    @Column(name = "photo_url", length = 255)
    private String photoUrl;

    @Column(columnDefinition = "TEXT")
    private String remarks;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public CropLossApplication() {}

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }

    public String getReferenceNo() { return referenceNo; }
    public void setReferenceNo(String referenceNo) { this.referenceNo = referenceNo; }

    public String getCropName() { return cropName; }
    public void setCropName(String cropName) { this.cropName = cropName; }

    public String getCauseOfLoss() { return causeOfLoss; }
    public void setCauseOfLoss(String causeOfLoss) { this.causeOfLoss = causeOfLoss; }

    public LocalDate getCalamityDate() { return calamityDate; }
    public void setCalamityDate(LocalDate calamityDate) { this.calamityDate = calamityDate; }

    public Double getAffectedArea() { return affectedArea; }
    public void setAffectedArea(Double affectedArea) { this.affectedArea = affectedArea; }

    public Integer getLossPercentage() { return lossPercentage; }
    public void setLossPercentage(Integer lossPercentage) { this.lossPercentage = lossPercentage; }

    public Double getExpectedCompensation() { return expectedCompensation; }
    public void setExpectedCompensation(Double expectedCompensation) { this.expectedCompensation = expectedCompensation; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

