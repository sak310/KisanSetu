package com.kisansetu.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDate;

public class CropLossRequest {

    @NotBlank(message = "Crop name is required")
    private String cropName;

    @NotBlank(message = "Cause of loss is required")
    private String causeOfLoss;

    @NotNull(message = "Calamity date is required")
    private LocalDate calamityDate;

    @NotNull(message = "Affected area is required")
    private Double affectedArea;

    @NotNull(message = "Loss percentage is required")
    private Integer lossPercentage;

    private Double expectedCompensation;
    private String photoUrl;
    private String remarks;

    // Optional farmer-friendly context & application details
    private String farmerName;
    private String mobile;
    private String district;
    private String taluka;
    private String village;
    private String cropVariety;
    private Double totalCropArea;
    private String landUnit;
    private String cropStage;
    private LocalDate sowingDate;
    private String lossDescription;

    public CropLossRequest() {}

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

    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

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
}
