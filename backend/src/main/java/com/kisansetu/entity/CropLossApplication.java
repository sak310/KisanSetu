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
    private String status = "SUBMITTED";

    @Column(name = "farmer_name_snapshot", length = 120)
    private String farmerNameSnapshot;

    @Column(name = "mobile_snapshot", length = 20)
    private String mobileSnapshot;

    @Column(length = 80)
    private String district;

    @Column(length = 80)
    private String taluka;

    @Column(length = 120)
    private String village;

    @Column(name = "crop_variety", length = 100)
    private String cropVariety;

    @Column(name = "total_crop_area")
    private Double totalCropArea;

    @Column(name = "land_unit", length = 20)
    private String landUnit = "ACRE";

    @Column(name = "crop_stage", length = 60)
    private String cropStage;

    @Column(name = "sowing_date")
    private LocalDate sowingDate;

    @Column(name = "loss_description", columnDefinition = "TEXT")
    private String lossDescription;

    @Column(name = "farmer_additional_info", columnDefinition = "TEXT")
    private String farmerAdditionalInfo;

    @Column(name = "admin_remarks", columnDefinition = "TEXT")
    private String adminRemarks;

    @Column(name = "additional_info_requested", columnDefinition = "TEXT")
    private String additionalInfoRequested;

    @Column(name = "reviewed_by_admin_id")
    private Long reviewedByAdminId;

    @Column(name = "reviewed_by_admin_username", length = 80)
    private String reviewedByAdminUsername;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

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

    public String getFarmerNameSnapshot() { return farmerNameSnapshot; }
    public void setFarmerNameSnapshot(String farmerNameSnapshot) { this.farmerNameSnapshot = farmerNameSnapshot; }

    public String getMobileSnapshot() { return mobileSnapshot; }
    public void setMobileSnapshot(String mobileSnapshot) { this.mobileSnapshot = mobileSnapshot; }

    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }

    public String getTaluka() { return taluka; }
    public void setTaluka(String taluka) { this.taluka = taluka; }

    public String getVillage() { return village; }
    public void setVillage(String village) { this.village = village; }

    public String getCropVariety() { return cropVariety; }
    public void setCropVariety(String cropVariety) { this.cropVariety = cropVariety; }

    public Double getTotalCropArea() { return totalCropArea; }
    public void setTotalCropArea(Double totalCropArea) { this.totalCropArea = totalCropArea; }

    public String getLandUnit() { return landUnit; }
    public void setLandUnit(String landUnit) { this.landUnit = landUnit; }

    public String getCropStage() { return cropStage; }
    public void setCropStage(String cropStage) { this.cropStage = cropStage; }

    public LocalDate getSowingDate() { return sowingDate; }
    public void setSowingDate(LocalDate sowingDate) { this.sowingDate = sowingDate; }

    public String getLossDescription() { return lossDescription; }
    public void setLossDescription(String lossDescription) { this.lossDescription = lossDescription; }

    public String getFarmerAdditionalInfo() { return farmerAdditionalInfo; }
    public void setFarmerAdditionalInfo(String farmerAdditionalInfo) { this.farmerAdditionalInfo = farmerAdditionalInfo; }

    public String getAdminRemarks() { return adminRemarks; }
    public void setAdminRemarks(String adminRemarks) { this.adminRemarks = adminRemarks; }

    public String getAdditionalInfoRequested() { return additionalInfoRequested; }
    public void setAdditionalInfoRequested(String additionalInfoRequested) { this.additionalInfoRequested = additionalInfoRequested; }

    public Long getReviewedByAdminId() { return reviewedByAdminId; }
    public void setReviewedByAdminId(Long reviewedByAdminId) { this.reviewedByAdminId = reviewedByAdminId; }

    public String getReviewedByAdminUsername() { return reviewedByAdminUsername; }
    public void setReviewedByAdminUsername(String reviewedByAdminUsername) { this.reviewedByAdminUsername = reviewedByAdminUsername; }

    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
}

