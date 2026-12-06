package com.kisansetu.dto;

public class CropHistoryDto {

    private Long id;
    private Long farmId;
    private Long cropId;
    private String cropName;
    private String season;
    private Integer harvestYear;
    private Double yieldQuintals;
    private Double marketPriceReceived;

    public CropHistoryDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }

    public Long getCropId() { return cropId; }
    public void setCropId(Long cropId) { this.cropId = cropId; }

    public String getCropName() { return cropName; }
    public void setCropName(String cropName) { this.cropName = cropName; }

    public String getSeason() { return season; }
    public void setSeason(String season) { this.season = season; }

    public Integer getHarvestYear() { return harvestYear; }
    public void setHarvestYear(Integer harvestYear) { this.harvestYear = harvestYear; }

    public Double getYieldQuintals() { return yieldQuintals; }
    public void setYieldQuintals(Double yieldQuintals) { this.yieldQuintals = yieldQuintals; }

    public Double getMarketPriceReceived() { return marketPriceReceived; }
    public void setMarketPriceReceived(Double marketPriceReceived) { this.marketPriceReceived = marketPriceReceived; }
}

