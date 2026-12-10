package com.kisansetu.entity;

import javax.persistence.*;

@Entity
@Table(name = "crop_agronomic_requirements")
public class CropAgronomicRequirement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "req_id")
    private Long reqId;

    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "crop_id", nullable = false, unique = true)
    private CropMaster crop;

    @Column(name = "suitable_soil_types", length = 255)
    private String suitableSoilTypes;

    @Column(name = "water_requirement", length = 40)
    private String waterRequirement;

    @Column(name = "suitable_seasons", length = 120)
    private String suitableSeasons;

    @Column(name = "temperature_range", length = 60)
    private String temperatureRange;

    @Column(name = "rainfall_requirement", length = 60)
    private String rainfallRequirement;

    @Column(name = "crop_duration_days")
    private Integer cropDurationDays;

    @Column(name = "source", length = 100)
    private String source = "ICAR / KisanSetu Agronomic Reference";

    @Column(name = "reliability_status", length = 40)
    private String reliabilityStatus = "VERIFIED";

    public Long getReqId() { return reqId; }
    public void setReqId(Long reqId) { this.reqId = reqId; }
    public CropMaster getCrop() { return crop; }
    public void setCrop(CropMaster crop) { this.crop = crop; }
    public String getSuitableSoilTypes() { return suitableSoilTypes; }
    public void setSuitableSoilTypes(String suitableSoilTypes) { this.suitableSoilTypes = suitableSoilTypes; }
    public String getWaterRequirement() { return waterRequirement; }
    public void setWaterRequirement(String waterRequirement) { this.waterRequirement = waterRequirement; }
    public String getSuitableSeasons() { return suitableSeasons; }
    public void setSuitableSeasons(String suitableSeasons) { this.suitableSeasons = suitableSeasons; }
    public String getTemperatureRange() { return temperatureRange; }
    public void setTemperatureRange(String temperatureRange) { this.temperatureRange = temperatureRange; }
    public String getRainfallRequirement() { return rainfallRequirement; }
    public void setRainfallRequirement(String rainfallRequirement) { this.rainfallRequirement = rainfallRequirement; }
    public Integer getCropDurationDays() { return cropDurationDays; }
    public void setCropDurationDays(Integer cropDurationDays) { this.cropDurationDays = cropDurationDays; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getReliabilityStatus() { return reliabilityStatus; }
    public void setReliabilityStatus(String reliabilityStatus) { this.reliabilityStatus = reliabilityStatus; }
}

