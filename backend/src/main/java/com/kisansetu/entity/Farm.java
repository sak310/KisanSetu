package com.kisansetu.entity;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "farms")
public class Farm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @Column(name = "farm_name", length = 120)
    private String farmName = "My Farm";

    @Column(name = "total_area", nullable = false)
    private Double totalArea = 5.0;

    @Column(name = "cultivated_area", nullable = false)
    private Double cultivatedArea = 4.5;

    @Column(name = "ownership_type", length = 50)
    private String ownershipType = "Owned";

    @Column(name = "land_type", length = 60)
    private String landType = "Agricultural Land";

    @Column(name = "soil_type", length = 60)
    private String soilType = "Medium Black Soil";

    @Column(name = "irrigation_type", length = 60)
    private String irrigationType = "Drip System";

    @Column(name = "water_source", length = 60)
    private String waterSource = "Open Well";

    @Column(name = "tractor_available")
    private Boolean tractorAvailable = true;

    @Column(name = "drip_available")
    private Boolean dripAvailable = true;

    @Column(name = "storage_available")
    private Boolean storageAvailable = false;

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

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }

    public String getFarmName() { return farmName; }
    public void setFarmName(String farmName) { this.farmName = farmName; }

    public Double getTotalArea() { return totalArea; }
    public void setTotalArea(Double totalArea) { this.totalArea = totalArea; }

    public Double getCultivatedArea() { return cultivatedArea; }
    public void setCultivatedArea(Double cultivatedArea) { this.cultivatedArea = cultivatedArea; }

    public String getOwnershipType() { return ownershipType; }
    public void setOwnershipType(String ownershipType) { this.ownershipType = ownershipType; }

    public String getLandType() { return landType; }
    public void setLandType(String landType) { this.landType = landType; }

    public String getSoilType() { return soilType; }
    public void setSoilType(String soilType) { this.soilType = soilType; }

    public String getIrrigationType() { return irrigationType; }
    public void setIrrigationType(String irrigationType) { this.irrigationType = irrigationType; }

    public String getWaterSource() { return waterSource; }
    public void setWaterSource(String waterSource) { this.waterSource = waterSource; }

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

    public List<CropHistory> getCropHistories() { return cropHistories; }
    public void setCropHistories(List<CropHistory> cropHistories) { this.cropHistories = cropHistories; }
}

