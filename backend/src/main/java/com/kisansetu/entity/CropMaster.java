package com.kisansetu.entity;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "crop_master")
public class CropMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "crop_id")
    private Long cropId;

    @Column(name = "crop_name", nullable = false, length = 100)
    private String cropName;

    @Column(name = "standardized_name", nullable = false, unique = true, length = 100)
    private String standardizedName;

    @Column(name = "crop_category", length = 60)
    private String cropCategory = "Other Crops";

    @Column(name = "crop_scientific_name", length = 120)
    private String cropScientificName;

    @Column(name = "crop_duration_days")
    private Integer cropDurationDays;

    @Column(name = "default_price_unit", nullable = false, length = 40)
    private String defaultPriceUnit = "INR/Quintal";

    @Column(name = "active_status", nullable = false)
    private Boolean activeStatus = true;

    @Column(name = "legacy_crop_id")
    private Long legacyCropId;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Long getCropId() { return cropId; }
    public void setCropId(Long cropId) { this.cropId = cropId; }
    public String getCropName() { return cropName; }
    public void setCropName(String cropName) { this.cropName = cropName; }
    public String getStandardizedName() { return standardizedName; }
    public void setStandardizedName(String standardizedName) { this.standardizedName = standardizedName; }
    public String getCropCategory() { return cropCategory; }
    public void setCropCategory(String cropCategory) { this.cropCategory = cropCategory; }
    public String getCropScientificName() { return cropScientificName; }
    public void setCropScientificName(String cropScientificName) { this.cropScientificName = cropScientificName; }
    public Integer getCropDurationDays() { return cropDurationDays; }
    public void setCropDurationDays(Integer cropDurationDays) { this.cropDurationDays = cropDurationDays; }
    public String getDefaultPriceUnit() { return defaultPriceUnit; }
    public void setDefaultPriceUnit(String defaultPriceUnit) { this.defaultPriceUnit = defaultPriceUnit; }
    public Boolean getActiveStatus() { return activeStatus; }
    public void setActiveStatus(Boolean activeStatus) { this.activeStatus = activeStatus; }
    public Long getLegacyCropId() { return legacyCropId; }
    public void setLegacyCropId(Long legacyCropId) { this.legacyCropId = legacyCropId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}

