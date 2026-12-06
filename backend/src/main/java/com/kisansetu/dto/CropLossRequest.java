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
}

