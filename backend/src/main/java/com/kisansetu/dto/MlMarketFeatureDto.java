package com.kisansetu.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Structured, traceable ML-ready market record DTO derived strictly from
 * verified stored AGMARKNET / OGD warehouse observations.
 */
public class MlMarketFeatureDto {

    private Long recordId;
    private String sourceRecordId;
    private String dataSource;
    private LocalDateTime lastFetchedAt;

    private String crop;
    private String cropCategory;
    private String state;
    private String district;
    private String mandi;
    private String variety;
    private String grade;
    private LocalDate arrivalDate;

    private Double minPrice;
    private Double maxPrice;
    private Double modalPrice;
    private String priceUnit;
    private Double priceSpread;

    private Double arrivalQuantity;
    private String arrivalUnit;

    // Temporal & Seasonal Indicators for Future ML Training
    private Integer year;
    private Integer month;
    private Integer dayOfYear;
    private Integer weekOfYear;
    private Integer quarter;
    private String agriculturalSeason;
    private Double monthSin;
    private Double monthCos;
    private Double lag7ModalPrice;
    private Double ma7ModalPrice;
    private Double ma30ModalPrice;

    public Long getRecordId() { return recordId; }
    public void setRecordId(Long recordId) { this.recordId = recordId; }
    public String getSourceRecordId() { return sourceRecordId; }
    public void setSourceRecordId(String sourceRecordId) { this.sourceRecordId = sourceRecordId; }
    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
    public LocalDateTime getLastFetchedAt() { return lastFetchedAt; }
    public void setLastFetchedAt(LocalDateTime lastFetchedAt) { this.lastFetchedAt = lastFetchedAt; }
    public String getCrop() { return crop; }
    public void setCrop(String crop) { this.crop = crop; }
    public String getCropCategory() { return cropCategory; }
    public void setCropCategory(String cropCategory) { this.cropCategory = cropCategory; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getMandi() { return mandi; }
    public void setMandi(String mandi) { this.mandi = mandi; }
    public String getVariety() { return variety; }
    public void setVariety(String variety) { this.variety = variety; }
    public String getGrade() { return grade; }
    public void setGrade(String grade) { this.grade = grade; }
    public LocalDate getArrivalDate() { return arrivalDate; }
    public void setArrivalDate(LocalDate arrivalDate) { this.arrivalDate = arrivalDate; }
    public Double getMinPrice() { return minPrice; }
    public void setMinPrice(Double minPrice) { this.minPrice = minPrice; }
    public Double getMaxPrice() { return maxPrice; }
    public void setMaxPrice(Double maxPrice) { this.maxPrice = maxPrice; }
    public Double getModalPrice() { return modalPrice; }
    public void setModalPrice(Double modalPrice) { this.modalPrice = modalPrice; }
    public String getPriceUnit() { return priceUnit; }
    public void setPriceUnit(String priceUnit) { this.priceUnit = priceUnit; }
    public Double getPriceSpread() { return priceSpread; }
    public void setPriceSpread(Double priceSpread) { this.priceSpread = priceSpread; }
    public Double getArrivalQuantity() { return arrivalQuantity; }
    public void setArrivalQuantity(Double arrivalQuantity) { this.arrivalQuantity = arrivalQuantity; }
    public String getArrivalUnit() { return arrivalUnit; }
    public void setArrivalUnit(String arrivalUnit) { this.arrivalUnit = arrivalUnit; }
    public Integer getYear() { return year; }
    public void setYear(Integer year) { this.year = year; }
    public Integer getMonth() { return month; }
    public void setMonth(Integer month) { this.month = month; }
    public Integer getDayOfYear() { return dayOfYear; }
    public void setDayOfYear(Integer dayOfYear) { this.dayOfYear = dayOfYear; }
    public Integer getWeekOfYear() { return weekOfYear; }
    public void setWeekOfYear(Integer weekOfYear) { this.weekOfYear = weekOfYear; }
    public Integer getQuarter() { return quarter; }
    public void setQuarter(Integer quarter) { this.quarter = quarter; }
    public String getAgriculturalSeason() { return agriculturalSeason; }
    public void setAgriculturalSeason(String agriculturalSeason) { this.agriculturalSeason = agriculturalSeason; }
    public Double getMonthSin() { return monthSin; }
    public void setMonthSin(Double monthSin) { this.monthSin = monthSin; }
    public Double getMonthCos() { return monthCos; }
    public void setMonthCos(Double monthCos) { this.monthCos = monthCos; }
    public Double getLag7ModalPrice() { return lag7ModalPrice; }
    public void setLag7ModalPrice(Double lag7ModalPrice) { this.lag7ModalPrice = lag7ModalPrice; }
    public Double getMa7ModalPrice() { return ma7ModalPrice; }
    public void setMa7ModalPrice(Double ma7ModalPrice) { this.ma7ModalPrice = ma7ModalPrice; }
    public Double getMa30ModalPrice() { return ma30ModalPrice; }
    public void setMa30ModalPrice(Double ma30ModalPrice) { this.ma30ModalPrice = ma30ModalPrice; }
}
