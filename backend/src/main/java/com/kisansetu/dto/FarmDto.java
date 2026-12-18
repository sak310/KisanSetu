package com.kisansetu.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class FarmDto {

    private Long id;
    private Long farmerId;

    // A. Farmer Information
    private String farmerName;
    private String mobile;
    private String state;
    private String district;
    private String taluka;
    private String village;
    private String preferredLanguage;

    // B. Land Information
    private String farmName;
    private String landUnit; // ACRE | HECTARE
    private Double totalArea;
    private Double cultivatedArea;
    private Double irrigatedArea;
    private Double rainfedArea;
    private Double totalAreaAcres;
    private Double cultivatedAreaAcres;
    private Double irrigatedAreaAcres;
    private String ownershipType;
    private String landType;
    private String soilType;
    private String soilFertility;
    private Double soilPh;
    private String landSlope;

    // C. Irrigation Information
    private String irrigationType;
    private String waterAvailability;
    private String waterSource;
    private String irrigationCycles;

    // D. Farming Information
    private String currentCrops;
    private Boolean cropPlanConfirmed;
    private String previousCrops;
    private String cropRotationHistory;
    private String preferredCrops;
    private Integer farmingExperienceYears;
    private String farmingMethod;
    private String sowingSeason;
    private LocalDate expectedSowingDate;
    private String expectedHarvestPeriod;

    // E. Additional Information
    private String fertilizerAvailability;
    private Boolean organicManureAvailable;
    private String machineryAccess;
    private String farmingConstraints;
    private String soilTestReportName;
    private String soilTestReportData;
    private Boolean tractorAvailable;
    private Boolean dripAvailable;
    private Boolean storageAvailable;

    // Audit & Recalculation Metadata
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<String> changedParameters;
    private List<String> affectedModules;
    private Boolean isDemo;

    public FarmDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFarmerId() { return farmerId; }
    public void setFarmerId(Long farmerId) { this.farmerId = farmerId; }
    public String getFarmerName() { return farmerName; }
    public void setFarmerName(String farmerName) { this.farmerName = farmerName; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getTaluka() { return taluka; }
    public void setTaluka(String taluka) { this.taluka = taluka; }
    public String getVillage() { return village; }
    public void setVillage(String village) { this.village = village; }
    public String getPreferredLanguage() { return preferredLanguage; }
    public void setPreferredLanguage(String preferredLanguage) { this.preferredLanguage = preferredLanguage; }
    public String getFarmName() { return farmName; }
    public void setFarmName(String farmName) { this.farmName = farmName; }
    public String getLandUnit() { return landUnit; }
    public void setLandUnit(String landUnit) { this.landUnit = landUnit; }
    public Double getTotalArea() { return totalArea; }
    public void setTotalArea(Double totalArea) { this.totalArea = totalArea; }
    public Double getCultivatedArea() { return cultivatedArea; }
    public void setCultivatedArea(Double cultivatedArea) { this.cultivatedArea = cultivatedArea; }
    public Double getIrrigatedArea() { return irrigatedArea; }
    public void setIrrigatedArea(Double irrigatedArea) { this.irrigatedArea = irrigatedArea; }
    public Double getRainfedArea() { return rainfedArea; }
    public void setRainfedArea(Double rainfedArea) { this.rainfedArea = rainfedArea; }
    public Double getTotalAreaAcres() { return totalAreaAcres; }
    public void setTotalAreaAcres(Double totalAreaAcres) { this.totalAreaAcres = totalAreaAcres; }
    public Double getCultivatedAreaAcres() { return cultivatedAreaAcres; }
    public void setCultivatedAreaAcres(Double cultivatedAreaAcres) { this.cultivatedAreaAcres = cultivatedAreaAcres; }
    public Double getIrrigatedAreaAcres() { return irrigatedAreaAcres; }
    public void setIrrigatedAreaAcres(Double irrigatedAreaAcres) { this.irrigatedAreaAcres = irrigatedAreaAcres; }
    public String getOwnershipType() { return ownershipType; }
    public void setOwnershipType(String ownershipType) { this.ownershipType = ownershipType; }
    public String getLandType() { return landType; }
    public void setLandType(String landType) { this.landType = landType; }
    public String getSoilType() { return soilType; }
    public void setSoilType(String soilType) { this.soilType = soilType; }
    public String getSoilFertility() { return soilFertility; }
    public void setSoilFertility(String soilFertility) { this.soilFertility = soilFertility; }
    public Double getSoilPh() { return soilPh; }
    public void setSoilPh(Double soilPh) { this.soilPh = soilPh; }
    public String getLandSlope() { return landSlope; }
    public void setLandSlope(String landSlope) { this.landSlope = landSlope; }
    public String getIrrigationType() { return irrigationType; }
    public void setIrrigationType(String irrigationType) { this.irrigationType = irrigationType; }
    public String getWaterAvailability() { return waterAvailability; }
    public void setWaterAvailability(String waterAvailability) { this.waterAvailability = waterAvailability; }
    public String getWaterSource() { return waterSource; }
    public void setWaterSource(String waterSource) { this.waterSource = waterSource; }
    public String getIrrigationCycles() { return irrigationCycles; }
    public void setIrrigationCycles(String irrigationCycles) { this.irrigationCycles = irrigationCycles; }
    public String getCurrentCrops() { return currentCrops; }
    public void setCurrentCrops(String currentCrops) { this.currentCrops = currentCrops; }
    public Boolean getCropPlanConfirmed() { return cropPlanConfirmed; }
    public void setCropPlanConfirmed(Boolean cropPlanConfirmed) { this.cropPlanConfirmed = cropPlanConfirmed; }
    public String getPreviousCrops() { return previousCrops; }
    public void setPreviousCrops(String previousCrops) { this.previousCrops = previousCrops; }
    public String getCropRotationHistory() { return cropRotationHistory; }
    public void setCropRotationHistory(String cropRotationHistory) { this.cropRotationHistory = cropRotationHistory; }
    public String getPreferredCrops() { return preferredCrops; }
    public void setPreferredCrops(String preferredCrops) { this.preferredCrops = preferredCrops; }
    public Integer getFarmingExperienceYears() { return farmingExperienceYears; }
    public void setFarmingExperienceYears(Integer farmingExperienceYears) { this.farmingExperienceYears = farmingExperienceYears; }
    public String getFarmingMethod() { return farmingMethod; }
    public void setFarmingMethod(String farmingMethod) { this.farmingMethod = farmingMethod; }
    public String getSowingSeason() { return sowingSeason; }
    public void setSowingSeason(String sowingSeason) { this.sowingSeason = sowingSeason; }
    public LocalDate getExpectedSowingDate() { return expectedSowingDate; }
    public void setExpectedSowingDate(LocalDate expectedSowingDate) { this.expectedSowingDate = expectedSowingDate; }
    public String getExpectedHarvestPeriod() { return expectedHarvestPeriod; }
    public void setExpectedHarvestPeriod(String expectedHarvestPeriod) { this.expectedHarvestPeriod = expectedHarvestPeriod; }
    public String getFertilizerAvailability() { return fertilizerAvailability; }
    public void setFertilizerAvailability(String fertilizerAvailability) { this.fertilizerAvailability = fertilizerAvailability; }
    public Boolean getOrganicManureAvailable() { return organicManureAvailable; }
    public void setOrganicManureAvailable(Boolean organicManureAvailable) { this.organicManureAvailable = organicManureAvailable; }
    public String getMachineryAccess() { return machineryAccess; }
    public void setMachineryAccess(String machineryAccess) { this.machineryAccess = machineryAccess; }
    public String getFarmingConstraints() { return farmingConstraints; }
    public void setFarmingConstraints(String farmingConstraints) { this.farmingConstraints = farmingConstraints; }
    public String getSoilTestReportName() { return soilTestReportName; }
    public void setSoilTestReportName(String soilTestReportName) { this.soilTestReportName = soilTestReportName; }
    public String getSoilTestReportData() { return soilTestReportData; }
    public void setSoilTestReportData(String soilTestReportData) { this.soilTestReportData = soilTestReportData; }
    public Boolean getTractorAvailable() { return tractorAvailable; }
    public void setTractorAvailable(Boolean tractorAvailable) { this.tractorAvailable = tractorAvailable; }
    public Boolean getDripAvailable() { return dripAvailable; }
    public void setDripAvailable(Boolean dripAvailable) { this.dripAvailable = dripAvailable; }
    public Boolean getStorageAvailable() { return storageAvailable; }
    public void setStorageAvailable(Boolean storageAvailable) { this.storageAvailable = storageAvailable; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public List<String> getChangedParameters() { return changedParameters; }
    public void setChangedParameters(List<String> changedParameters) { this.changedParameters = changedParameters; }
    public List<String> getAffectedModules() { return affectedModules; }
    public void setAffectedModules(List<String> affectedModules) { this.affectedModules = affectedModules; }
    public Boolean getIsDemo() { return isDemo; }
    public void setIsDemo(Boolean isDemo) { this.isDemo = isDemo; }
}
