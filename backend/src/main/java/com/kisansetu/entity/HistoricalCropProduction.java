package com.kisansetu.entity;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "historical_crop_production")
public class HistoricalCropProduction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "production_id")
    private Long productionId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "crop_id", nullable = false)
    private CropMaster crop;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "district_id", nullable = false)
    private DistrictMaster district;

    @Column(name = "agricultural_year", nullable = false, length = 20)
    private String agriculturalYear;

    @Column(name = "year_start", nullable = false)
    private Integer yearStart;

    @Column(name = "season", nullable = false, length = 40)
    private String season;

    @Column(name = "cultivated_area")
    private Double cultivatedArea;

    @Column(name = "production_quantity")
    private Double productionQuantity;

    @Column(name = "yield_per_hectare")
    private Double yieldPerHectare;

    @Column(name = "unit", length = 40)
    private String unit = "Tonnes / Ha";

    @Column(name = "source", nullable = false, length = 100)
    private String source;

    @Column(name = "publication_year", length = 20)
    private String publicationYear;

    @Column(name = "quality_status", length = 40)
    private String qualityStatus = "VERIFIED";

    @Column(name = "imported_at", insertable = false, updatable = false)
    private LocalDateTime importedAt;

    public Long getProductionId() { return productionId; }
    public void setProductionId(Long productionId) { this.productionId = productionId; }
    public CropMaster getCrop() { return crop; }
    public void setCrop(CropMaster crop) { this.crop = crop; }
    public DistrictMaster getDistrict() { return district; }
    public void setDistrict(DistrictMaster district) { this.district = district; }
    public String getAgriculturalYear() { return agriculturalYear; }
    public void setAgriculturalYear(String agriculturalYear) { this.agriculturalYear = agriculturalYear; }
    public Integer getYearStart() { return yearStart; }
    public void setYearStart(Integer yearStart) { this.yearStart = yearStart; }
    public String getSeason() { return season; }
    public void setSeason(String season) { this.season = season; }
    public Double getCultivatedArea() { return cultivatedArea; }
    public void setCultivatedArea(Double cultivatedArea) { this.cultivatedArea = cultivatedArea; }
    public Double getProductionQuantity() { return productionQuantity; }
    public void setProductionQuantity(Double productionQuantity) { this.productionQuantity = productionQuantity; }
    public Double getYieldPerHectare() { return yieldPerHectare; }
    public void setYieldPerHectare(Double yieldPerHectare) { this.yieldPerHectare = yieldPerHectare; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getPublicationYear() { return publicationYear; }
    public void setPublicationYear(String publicationYear) { this.publicationYear = publicationYear; }
    public String getQualityStatus() { return qualityStatus; }
    public void setQualityStatus(String qualityStatus) { this.qualityStatus = qualityStatus; }
    public LocalDateTime getImportedAt() { return importedAt; }
}

