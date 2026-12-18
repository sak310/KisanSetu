package com.kisansetu.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class CropLossResponse {

    private Long id;
    private String referenceNo;
    private String farmerName;
    private String mobile;
    private String district;
    private String taluka;
    private String village;
    private String cropName;
    private String cropVariety;
    private Double totalCropArea;
    private String landUnit;
    private String cropStage;
    private LocalDate sowingDate;
    private String causeOfLoss;
    private LocalDate calamityDate;
    private Double affectedArea;
    private Integer lossPercentage;
    private Double expectedCompensation;
    private String status;
    private String remarks;
    private String lossDescription;
    private String farmerAdditionalInfo;
    private String adminRemarks;
    private String additionalInfoRequested;
    private String reviewedByUsername;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<Map<String, Object>> attachments;
    private List<Map<String, Object>> statusHistory;
    private List<Map<String, Object>> schemeRecommendations;

    public CropLossResponse() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getReferenceNo() { return referenceNo; }
    public void setReferenceNo(String referenceNo) { this.referenceNo = referenceNo; }

    public String getFarmerName() { return farmerName; }
    public void setFarmerName(String farmerName) { this.farmerName = farmerName; }

    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }

    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }

    public String getTaluka() { return taluka; }
    public void setTaluka(String taluka) { this.taluka = taluka; }

    public String getVillage() { return village; }
    public void setVillage(String village) { this.village = village; }

    public String getCropName() { return cropName; }
    public void setCropName(String cropName) { this.cropName = cropName; }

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

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public String getLossDescription() { return lossDescription; }
    public void setLossDescription(String lossDescription) { this.lossDescription = lossDescription; }

    public String getFarmerAdditionalInfo() { return farmerAdditionalInfo; }
    public void setFarmerAdditionalInfo(String farmerAdditionalInfo) { this.farmerAdditionalInfo = farmerAdditionalInfo; }

    public String getAdminRemarks() { return adminRemarks; }
    public void setAdminRemarks(String adminRemarks) { this.adminRemarks = adminRemarks; }

    public String getAdditionalInfoRequested() { return additionalInfoRequested; }
    public void setAdditionalInfoRequested(String additionalInfoRequested) { this.additionalInfoRequested = additionalInfoRequested; }

    public String getReviewedByUsername() { return reviewedByUsername; }
    public void setReviewedByUsername(String reviewedByUsername) { this.reviewedByUsername = reviewedByUsername; }

    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<Map<String, Object>> getAttachments() { return attachments; }
    public void setAttachments(List<Map<String, Object>> attachments) { this.attachments = attachments; }

    public List<Map<String, Object>> getStatusHistory() { return statusHistory; }
    public void setStatusHistory(List<Map<String, Object>> statusHistory) { this.statusHistory = statusHistory; }

    public List<Map<String, Object>> getSchemeRecommendations() { return schemeRecommendations; }
    public void setSchemeRecommendations(List<Map<String, Object>> schemeRecommendations) { this.schemeRecommendations = schemeRecommendations; }
}
