package com.kisansetu.entity;

import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "farms")
public class Farm {

    public static final double HECTARE_TO_ACRE = 2.47105;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @Column(name = "farm_name", length = 120)
    private String farmName = "My Farm";

    // Land Information
    @Column(name = "land_unit", length = 20)
    private String landUnit = "ACRE"; // ACRE | HECTARE

    @Column(name = "total_area", nullable = false)
    private Double totalArea = 5.0;

    @Column(name = "cultivated_area", nullable = false)
    private Double cultivatedArea = 4.5;

    @Column(name = "irrigated_area")
    private Double irrigatedArea = 3.5;

    @Column(name = "rainfed_area")
    private Double rainfedArea = 1.5;

    @Column(name = "ownership_type", length = 50)
    private String ownershipType = "Owned";

    @Column(name = "land_type", length = 60)
    private String landType = "Agricultural Land";

    @Column(name = "soil_type", length = 60)
    private String soilType = "Black";

    @Column(name = "soil_fertility", length = 30)
    private String soilFertility = "Medium";

    @Column(name = "soil_ph")
    private Double soilPh;

    @Column(name = "land_slope", length = 40)
    private String landSlope;

    // Irrigation Information
    @Column(name = "irrigation_type", length = 60)
    private String irrigationType = "Drip";

    @Column(name = "water_availability", length = 30)
    private String waterAvailability = "Medium";

    @Column(name = "water_source", length = 60)
    private String waterSource = "Open Well";

    @Column(name = "irrigation_cycles", length = 60)
    private String irrigationCycles;

    // Farming Information
    @Column(name = "current_crops", length = 255)
    private String currentCrops = "Onion";

    @Column(name = "crop_plan_confirmed")
    private Boolean cropPlanConfirmed = false;

    @Column(name = "previous_crops", length = 255)
    private String previousCrops = "Soybean, Wheat";

    @Column(name = "crop_rotation_history", length = 300)
    private String cropRotationHistory;

    @Column(name = "preferred_crops", length = 255)
    private String preferredCrops = "Onion, Soybean, Tomato";

    @Column(name = "farming_experience_years")
    private Integer farmingExperienceYears;

    @Column(name = "farming_method", length = 40)
    private String farmingMethod = "Modern";

    @Column(name = "sowing_season", length = 40)
    private String sowingSeason = "Rabi";

    @Column(name = "expected_sowing_date")
    private LocalDate expectedSowingDate;

    @Column(name = "expected_harvest_period", length = 80)
    private String expectedHarvestPeriod;

    // Additional Information & Resources
    @Column(name = "fertilizer_availability", length = 40)
    private String fertilizerAvailability = "Available";

    @Column(name = "organic_manure_available")
    private Boolean organicManureAvailable = true;

    @Column(name = "machinery_access", length = 150)
    private String machineryAccess;

    @Column(name = "farming_constraints", length = 500)
    private String farmingConstraints;

    @Column(name = "soil_test_report_name", length = 200)
    private String soilTestReportName;

    @Lob
    @Column(name = "soil_test_report_data")
    private String soilTestReportData;

    @Column(name = "last_changed_parameters", length = 400)
    private String lastChangedParameters;

    @Column(name = "tractor_available")
    private Boolean tractorAvailable = true;

    @Column(name = "drip_available")
    private Boolean dripAvailable = true;

    @Column(name = "storage_available")
    private Boolean storageAvailable = false;

    @Column(name = "is_demo")
    private Boolean isDemo = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "farm", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<CropHistory> cropHistories = new ArrayList<>();

    public Farm() {}

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public double toAcres(Double value) {
        if (value == null || value <= 0) return 0.0;
        boolean isHa = "HECTARE".equalsIgnoreCase(this.landUnit) || "HA".equalsIgnoreCase(this.landUnit);
        return isHa ? (value * HECTARE_TO_ACRE) : value;
    }

    public double getTotalAreaInAcres() {
        return Math.round(toAcres(this.totalArea) * 100.0) / 100.0;
    }

    public double getCultivatedAreaInAcres() {
        double val = (this.cultivatedArea != null && this.cultivatedArea > 0) ? this.cultivatedArea : (this.totalArea != null ? this.totalArea : 0.0);
        return Math.round(toAcres(val) * 100.0) / 100.0;
    }

    public double getIrrigatedAreaInAcres() {
        return Math.round(toAcres(this.irrigatedArea) * 100.0) / 100.0;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }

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

    public String getLastChangedParameters() { return lastChangedParameters; }
    public void setLastChangedParameters(String lastChangedParameters) { this.lastChangedParameters = lastChangedParameters; }

    public Boolean getTractorAvailable() { return tractorAvailable; }
    public void setTractorAvailable(Boolean tractorAvailable) { this.tractorAvailable = tractorAvailable; }

    public Boolean getDripAvailable() { return dripAvailable; }
    public void setDripAvailable(Boolean dripAvailable) { this.dripAvailable = dripAvailable; }

    public Boolean getStorageAvailable() { return storageAvailable; }
    public void setStorageAvailable(Boolean storageAvailable) { this.storageAvailable = storageAvailable; }

    public Boolean getIsDemo() { return isDemo; }
    public void setIsDemo(Boolean isDemo) { this.isDemo = isDemo; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<CropHistory> getCropHistories() { return cropHistories; }
    public void setCropHistories(List<CropHistory> cropHistories) { this.cropHistories = cropHistories; }
}
