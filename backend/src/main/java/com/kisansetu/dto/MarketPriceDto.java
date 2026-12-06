package com.kisansetu.dto;

import java.time.LocalDate;

public class MarketPriceDto {

    private Long id;
    private Long cropId;
    private String cropName;
    private Long marketId;
    private String marketName;
    private String district;
    private Double modalPrice;
    private Double minPrice;
    private Double maxPrice;
    private LocalDate priceDate;
    private String trend;
    private String demandLevel;
    private String supplyLevel;
    private Double arrivalQuintals;
    private String variety;
    private String grade;
    private String dataSource;

    public MarketPriceDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCropId() { return cropId; }
    public void setCropId(Long cropId) { this.cropId = cropId; }

    public String getCropName() { return cropName; }
    public void setCropName(String cropName) { this.cropName = cropName; }

    public Long getMarketId() { return marketId; }
    public void setMarketId(Long marketId) { this.marketId = marketId; }

    public String getMarketName() { return marketName; }
    public void setMarketName(String marketName) { this.marketName = marketName; }

    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }

    public Double getModalPrice() { return modalPrice; }
    public void setModalPrice(Double modalPrice) { this.modalPrice = modalPrice; }

    public Double getMinPrice() { return minPrice; }
    public void setMinPrice(Double minPrice) { this.minPrice = minPrice; }

    public Double getMaxPrice() { return maxPrice; }
    public void setMaxPrice(Double maxPrice) { this.maxPrice = maxPrice; }

    public LocalDate getPriceDate() { return priceDate; }
    public void setPriceDate(LocalDate priceDate) { this.priceDate = priceDate; }

    public String getTrend() { return trend; }
    public void setTrend(String trend) { this.trend = trend; }

    public String getDemandLevel() { return demandLevel; }
    public void setDemandLevel(String demandLevel) { this.demandLevel = demandLevel; }

    public String getSupplyLevel() { return supplyLevel; }
    public void setSupplyLevel(String supplyLevel) { this.supplyLevel = supplyLevel; }

    public Double getArrivalQuintals() { return arrivalQuintals; }
    public void setArrivalQuintals(Double arrivalQuintals) { this.arrivalQuintals = arrivalQuintals; }

    public String getVariety() { return variety; }
    public void setVariety(String variety) { this.variety = variety; }

    public String getGrade() { return grade; }
    public void setGrade(String grade) { this.grade = grade; }

    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
}

