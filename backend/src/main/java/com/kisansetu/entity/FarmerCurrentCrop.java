package com.kisansetu.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;

import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "farmer_current_crops", indexes = {
        @Index(name = "idx_fcc_crop_status_archived", columnList = "crop_name, archived_to_previous, crop_status"),
        @Index(name = "idx_fcc_farmer_crop", columnList = "farmer_id, crop_name")
})
public class FarmerCurrentCrop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @Column(name = "crop_name", nullable = false, length = 80)
    private String cropName;

    @Column(length = 100)
    private String variety = "Local";

    @Column(name = "cultivated_area", nullable = false)
    private Double cultivatedArea;

    @Column(name = "area_unit", nullable = false, length = 20)
    private String areaUnit = "ACRE";

    @Column(nullable = false, length = 80)
    private String district;

    @Column(name = "farm_location", length = 180)
    private String farmLocation;

    @Column(name = "sowing_date")
    private LocalDate sowingDate;

    @Column(name = "expected_harvest_date")
    private LocalDate expectedHarvestDate;

    @Column(nullable = false, length = 40)
    private String season = "Rabi";

    @Column(name = "irrigation_method", length = 60)
    private String irrigationMethod = "Drip";

    @Column(name = "growth_stage", nullable = false, length = 40)
    private String growthStage = "PLANNED";

    @Column(name = "crop_status", nullable = false, length = 40)
    private String cropStatus = "PLANNED";

    @Column(name = "expected_yield")
    private Double expectedYield;

    @Column(name = "yield_unit", length = 30)
    private String yieldUnit = "Quintal";

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "archived_to_previous", nullable = false)
    private Boolean archivedToPrevious = false;

    @Column(name = "is_demo")
    private Boolean isDemo = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public String getCropName() { return cropName; }
    public void setCropName(String cropName) { this.cropName = cropName; }
    public String getVariety() { return variety; }
    public void setVariety(String variety) { this.variety = variety; }
    public Double getCultivatedArea() { return cultivatedArea; }
    public void setCultivatedArea(Double cultivatedArea) { this.cultivatedArea = cultivatedArea; }
    public String getAreaUnit() { return areaUnit; }
    public void setAreaUnit(String areaUnit) { this.areaUnit = areaUnit; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getFarmLocation() { return farmLocation; }
    public void setFarmLocation(String farmLocation) { this.farmLocation = farmLocation; }
    public LocalDate getSowingDate() { return sowingDate; }
    public void setSowingDate(LocalDate sowingDate) { this.sowingDate = sowingDate; }
    public LocalDate getExpectedHarvestDate() { return expectedHarvestDate; }
    public void setExpectedHarvestDate(LocalDate expectedHarvestDate) { this.expectedHarvestDate = expectedHarvestDate; }
    public String getSeason() { return season; }
    public void setSeason(String season) { this.season = season; }
    public String getIrrigationMethod() { return irrigationMethod; }
    public void setIrrigationMethod(String irrigationMethod) { this.irrigationMethod = irrigationMethod; }
    public String getGrowthStage() { return growthStage; }
    public void setGrowthStage(String growthStage) { this.growthStage = growthStage; }
    public String getCropStatus() { return cropStatus; }
    public void setCropStatus(String cropStatus) { this.cropStatus = cropStatus; }
    public Double getExpectedYield() { return expectedYield; }
    public void setExpectedYield(Double expectedYield) { this.expectedYield = expectedYield; }
    public String getYieldUnit() { return yieldUnit; }
    public void setYieldUnit(String yieldUnit) { this.yieldUnit = yieldUnit; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Boolean getArchivedToPrevious() { return archivedToPrevious; }
    public void setArchivedToPrevious(Boolean archivedToPrevious) { this.archivedToPrevious = archivedToPrevious; }
    public Boolean getIsDemo() { return isDemo; }
    public void setIsDemo(Boolean isDemo) { this.isDemo = isDemo; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
