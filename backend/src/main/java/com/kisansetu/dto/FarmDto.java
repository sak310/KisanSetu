package com.kisansetu.dto;

public class FarmDto {

    private Long id;
    private Long farmerId;
    private String farmName;
    private Double totalArea;
    private Double cultivatedArea;
    private String ownershipType;
    private String landType;
    private String soilType;
    private String irrigationType;
    private String waterSource;
    private Boolean tractorAvailable;
    private Boolean dripAvailable;
    private Boolean storageAvailable;

    public FarmDto() {}

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFarmerId() { return farmerId; }
    public void setFarmerId(Long farmerId) { this.farmerId = farmerId; }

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
}

