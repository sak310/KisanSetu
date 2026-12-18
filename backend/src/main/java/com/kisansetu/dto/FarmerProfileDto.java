package com.kisansetu.dto;

import java.time.LocalDateTime;

public class FarmerProfileDto {

    private Long id;
    private Long userId;
    private String username;
    private String fullName;
    private String mobile;
    private String email;
    private String state;
    private String district;
    private String taluka;
    private String village;
    private String preferredLanguage;
    private Integer age;
    private String maskedAadhaar;
    private String profilePhotoUrl;
    private Double farmArea;
    private String landUnit;
    private String currentCrop;
    private Double irrigatedArea;
    private Double rainfedArea;
    private Double cultivatedArea;
    private String soilType;
    private String irrigationType;
    private String farmingMethod;
    private String soilFertility;
    private String waterAvailability;
    private String waterSource;
    private String farmName;
    private String preferredCrops;
    private String previousCrops;
    private String sowingSeason;
    private java.time.LocalDate expectedSowingDate;
    private String expectedHarvestPeriod;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDemo;

    public FarmerProfileDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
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
    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }
    public String getMaskedAadhaar() { return maskedAadhaar; }
    public void setMaskedAadhaar(String maskedAadhaar) { this.maskedAadhaar = maskedAadhaar; }
    public String getProfilePhotoUrl() { return profilePhotoUrl; }
    public void setProfilePhotoUrl(String profilePhotoUrl) { this.profilePhotoUrl = profilePhotoUrl; }
    public Double getFarmArea() { return farmArea; }
    public void setFarmArea(Double farmArea) { this.farmArea = farmArea; }
    public String getLandUnit() { return landUnit; }
    public void setLandUnit(String landUnit) { this.landUnit = landUnit; }
    public String getCurrentCrop() { return currentCrop; }
    public void setCurrentCrop(String currentCrop) { this.currentCrop = currentCrop; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public Double getIrrigatedArea() { return irrigatedArea; }
    public void setIrrigatedArea(Double irrigatedArea) { this.irrigatedArea = irrigatedArea; }
    public Double getRainfedArea() { return rainfedArea; }
    public void setRainfedArea(Double rainfedArea) { this.rainfedArea = rainfedArea; }
    public Double getCultivatedArea() { return cultivatedArea; }
    public void setCultivatedArea(Double cultivatedArea) { this.cultivatedArea = cultivatedArea; }
    public String getSoilType() { return soilType; }
    public void setSoilType(String soilType) { this.soilType = soilType; }
    public String getIrrigationType() { return irrigationType; }
    public void setIrrigationType(String irrigationType) { this.irrigationType = irrigationType; }
    public String getFarmingMethod() { return farmingMethod; }
    public void setFarmingMethod(String farmingMethod) { this.farmingMethod = farmingMethod; }
    public String getSoilFertility() { return soilFertility; }
    public void setSoilFertility(String soilFertility) { this.soilFertility = soilFertility; }
    public String getWaterAvailability() { return waterAvailability; }
    public void setWaterAvailability(String waterAvailability) { this.waterAvailability = waterAvailability; }
    public String getWaterSource() { return waterSource; }
    public void setWaterSource(String waterSource) { this.waterSource = waterSource; }
    public String getFarmName() { return farmName; }
    public void setFarmName(String farmName) { this.farmName = farmName; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getPreferredCrops() { return preferredCrops; }
    public void setPreferredCrops(String preferredCrops) { this.preferredCrops = preferredCrops; }
    public String getPreviousCrops() { return previousCrops; }
    public void setPreviousCrops(String previousCrops) { this.previousCrops = previousCrops; }
    public String getSowingSeason() { return sowingSeason; }
    public void setSowingSeason(String sowingSeason) { this.sowingSeason = sowingSeason; }
    public java.time.LocalDate getExpectedSowingDate() { return expectedSowingDate; }
    public void setExpectedSowingDate(java.time.LocalDate expectedSowingDate) { this.expectedSowingDate = expectedSowingDate; }
    public String getExpectedHarvestPeriod() { return expectedHarvestPeriod; }
    public void setExpectedHarvestPeriod(String expectedHarvestPeriod) { this.expectedHarvestPeriod = expectedHarvestPeriod; }
    public Boolean getIsDemo() { return isDemo; }
    public void setIsDemo(Boolean isDemo) { this.isDemo = isDemo; }
}
