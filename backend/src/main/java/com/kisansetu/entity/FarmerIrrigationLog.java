package com.kisansetu.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;

import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "farmer_irrigation_logs")
public class FarmerIrrigationLog {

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

    @Column(name = "irrigation_date", nullable = false)
    private LocalDate irrigationDate;

    @Column(name = "water_quantity_liters")
    private Double waterQuantityLiters;

    @Column(name = "irrigation_method", length = 60)
    private String irrigationMethod = "Drip";

    @Column(name = "duration_minutes")
    private Integer durationMinutes;

    @Column(name = "task_status", nullable = false, length = 30)
    private String taskStatus = "COMPLETED";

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
    public LocalDate getIrrigationDate() { return irrigationDate; }
    public void setIrrigationDate(LocalDate irrigationDate) { this.irrigationDate = irrigationDate; }
    public Double getWaterQuantityLiters() { return waterQuantityLiters; }
    public void setWaterQuantityLiters(Double waterQuantityLiters) { this.waterQuantityLiters = waterQuantityLiters; }
    public String getIrrigationMethod() { return irrigationMethod; }
    public void setIrrigationMethod(String irrigationMethod) { this.irrigationMethod = irrigationMethod; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
    public String getTaskStatus() { return taskStatus; }
    public void setTaskStatus(String taskStatus) { this.taskStatus = taskStatus; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
