package com.kisansetu.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;

import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "farmer_previous_crops")
public class FarmerPreviousCrop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @Column(name = "source_current_crop_id")
    private Long sourceCurrentCropId;

    @Column(name = "crop_name", nullable = false, length = 80)
    private String cropName;

    @Column(length = 100)
    private String variety = "Local";

    @Column(name = "cultivated_area")
    private Double cultivatedArea;

    @Column(name = "area_unit", length = 20)
    private String areaUnit = "ACRE";

    @Column(name = "sowing_date")
    private LocalDate sowingDate;

    @Column(name = "harvest_date")
    private LocalDate harvestDate;

    @Column(name = "actual_yield")
    private Double actualYield;

    @Column(name = "yield_unit", length = 30)
    private String yieldUnit = "Quintal";

    @Column(name = "selling_price")
    private Double sellingPrice;

    @Column(name = "mandi_sold", length = 120)
    private String mandiSold;

    @Column(name = "total_revenue")
    private Double totalRevenue;

    @Column(name = "cultivation_expenses")
    private Double cultivationExpenses;

    @Column(nullable = false, length = 40)
    private String season = "Rabi";

    @Column(name = "crop_year")
    private Integer cropYear;

    @Column(name = "sowing_period", length = 60)
    private String sowingPeriod;

    @Column(name = "harvest_period", length = 60)
    private String harvestPeriod;

    @Column(name = "is_demo")
    private Boolean isDemo = false;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public Long getSourceCurrentCropId() { return sourceCurrentCropId; }
    public void setSourceCurrentCropId(Long sourceCurrentCropId) { this.sourceCurrentCropId = sourceCurrentCropId; }
    public String getCropName() { return cropName; }
    public void setCropName(String cropName) { this.cropName = cropName; }
    public String getVariety() { return variety; }
    public void setVariety(String variety) { this.variety = variety; }
    public Double getCultivatedArea() { return cultivatedArea; }
    public void setCultivatedArea(Double cultivatedArea) { this.cultivatedArea = cultivatedArea; }
    public String getAreaUnit() { return areaUnit; }
    public void setAreaUnit(String areaUnit) { this.areaUnit = areaUnit; }
    public LocalDate getSowingDate() { return sowingDate; }
    public void setSowingDate(LocalDate sowingDate) { this.sowingDate = sowingDate; }
    public LocalDate getHarvestDate() { return harvestDate; }
    public void setHarvestDate(LocalDate harvestDate) { this.harvestDate = harvestDate; }
    public Double getActualYield() { return actualYield; }
    public void setActualYield(Double actualYield) { this.actualYield = actualYield; }
    public String getYieldUnit() { return yieldUnit; }
    public void setYieldUnit(String yieldUnit) { this.yieldUnit = yieldUnit; }
    public Double getSellingPrice() { return sellingPrice; }
    public void setSellingPrice(Double sellingPrice) { this.sellingPrice = sellingPrice; }
    public String getMandiSold() { return mandiSold; }
    public void setMandiSold(String mandiSold) { this.mandiSold = mandiSold; }
    public Double getTotalRevenue() { return totalRevenue; }
    public void setTotalRevenue(Double totalRevenue) { this.totalRevenue = totalRevenue; }
    public Double getCultivationExpenses() { return cultivationExpenses; }
    public void setCultivationExpenses(Double cultivationExpenses) { this.cultivationExpenses = cultivationExpenses; }
    public String getSeason() { return season; }
    public void setSeason(String season) { this.season = season; }
    public Integer getCropYear() { return cropYear; }
    public void setCropYear(Integer cropYear) { this.cropYear = cropYear; }
    public String getSowingPeriod() { return sowingPeriod; }
    public void setSowingPeriod(String sowingPeriod) { this.sowingPeriod = sowingPeriod; }
    public String getHarvestPeriod() { return harvestPeriod; }
    public void setHarvestPeriod(String harvestPeriod) { this.harvestPeriod = harvestPeriod; }
    public Boolean getIsDemo() { return isDemo; }
    public void setIsDemo(Boolean isDemo) { this.isDemo = isDemo; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
