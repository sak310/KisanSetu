package com.kisansetu.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;

import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "farmer_fertilizer_logs")
public class FarmerFertilizerLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @Column(name = "current_crop_id")
    private Long currentCropId;

    @Column(name = "crop_name", nullable = false, length = 80)
    private String cropName;

    @Column(name = "fertilizer_name", nullable = false, length = 120)
    private String fertilizerName;

    @Column(name = "nutrient_category", length = 60)
    private String nutrientCategory;

    @Column(name = "application_date", nullable = false)
    private LocalDate applicationDate;

    @Column
    private Double quantity;

    @Column(name = "quantity_unit", length = 30)
    private String quantityUnit = "kg";

    @Column(name = "area_treated")
    private Double areaTreated;

    @Column(name = "application_method", length = 80)
    private String applicationMethod = "Soil Application";

    @Column(name = "growth_stage", length = 40)
    private String growthStage;

    @Column(length = 500)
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
    public Long getCurrentCropId() { return currentCropId; }
    public void setCurrentCropId(Long currentCropId) { this.currentCropId = currentCropId; }
    public String getCropName() { return cropName; }
    public void setCropName(String cropName) { this.cropName = cropName; }
    public String getFertilizerName() { return fertilizerName; }
    public void setFertilizerName(String fertilizerName) { this.fertilizerName = fertilizerName; }
    public String getNutrientCategory() { return nutrientCategory; }
    public void setNutrientCategory(String nutrientCategory) { this.nutrientCategory = nutrientCategory; }
    public LocalDate getApplicationDate() { return applicationDate; }
    public void setApplicationDate(LocalDate applicationDate) { this.applicationDate = applicationDate; }
    public Double getQuantity() { return quantity; }
    public void setQuantity(Double quantity) { this.quantity = quantity; }
    public String getQuantityUnit() { return quantityUnit; }
    public void setQuantityUnit(String quantityUnit) { this.quantityUnit = quantityUnit; }
    public Double getAreaTreated() { return areaTreated; }
    public void setAreaTreated(Double areaTreated) { this.areaTreated = areaTreated; }
    public String getApplicationMethod() { return applicationMethod; }
    public void setApplicationMethod(String applicationMethod) { this.applicationMethod = applicationMethod; }
    public String getGrowthStage() { return growthStage; }
    public void setGrowthStage(String growthStage) { this.growthStage = growthStage; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
