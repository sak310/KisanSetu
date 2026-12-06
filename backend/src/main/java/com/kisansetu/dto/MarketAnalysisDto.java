package com.kisansetu.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class MarketAnalysisDto {

    private String cropName;
    private String district;
    private String marketName;
    private String marketDistrict;
    private String variety;
    private String unit = "Quintal";
    private String dataSource;

    private boolean dataAvailable;
    private boolean sufficientHistory;
    private boolean forecastAvailable;
    private String forecastLimitationCode;
    private boolean seasonalAnalysisAvailable;
    private String seasonalLimitationCode;
    private String forecastMethod;

    // Reporting & Sync Metadata
    private LocalDate earliestPriceDate;
    private LocalDate currentPriceDate;
    private Integer observationCount;
    private Long historySpanDays;
    private Integer distinctYearsCount;
    private LocalDateTime lastSyncAt;
    private String syncStatus;

    // Actual Current & Moving Averages
    private Double currentPrice;
    private Double latestMinPrice;
    private Double latestMaxPrice;
    private Double ma7;
    private Double ma30;
    private Double ma60;
    private Double ma90;

    // Historical Monthly & Extreme Metrics
    private Double currentMonthAverage;
    private Double previousMonthAverage;
    private Double twoMonthAverage;
    private Double monthOverMonthChangePct;
    private Double highestRecordedPrice;
    private LocalDate highestRecordedDate;
    private Double lowestRecordedPrice;
    private LocalDate lowestRecordedDate;

    // Percentage Changes & Classifications
    private Double pctChangeVs7d;
    private Double pctChangeVs30d;
    private Double pctChangeVs60d;
    private Double percentageChange;
    private String priceStatusCode;   // INCREASING | DECREASING | STABLE | UNAVAILABLE
    private String recentTrendCode;   // UPWARD | DOWNWARD | UNCHANGED | UNAVAILABLE

    // Demand & Arrivals (Strictly Real)
    private String demandStatusCode;  // HIGH | MODERATE | LOW | UNAVAILABLE
    private String supplyLevel;
    private Double arrivalQuintals;

    // Seasonal Insights (Populated ONLY when multi-year history exists)
    private Integer peakSeasonalMonth;
    private Integer lowSeasonalMonth;
    private Double sameMonthMultiYearAvg;

    // Forecast Summary & Range (Populated ONLY when forecastAvailable == true)
    private Double nextMonthExpectedPrice;
    private Double highestExpectedPrice;
    private Integer highestMonthIndex;
    private Double lowestExpectedPrice;
    private Integer lowestMonthIndex;
    private Double averageExpectedPrice;
    private Double forecastLowBound;
    private Double forecastHighBound;
    private Integer opportunityScore;

    private List<PricePointDto> historicalSeries;
    private List<ForecastPointDto> forecastSeries;

    public static class PricePointDto {
        private LocalDate date;
        private Double modalPrice;
        private Double minPrice;
        private Double maxPrice;
        private Double arrivalQuintals;
        private String variety;

        public PricePointDto() {}

        public PricePointDto(LocalDate date, Double modalPrice, Double minPrice, Double maxPrice, Double arrivalQuintals, String variety) {
            this.date = date;
            this.modalPrice = modalPrice;
            this.minPrice = minPrice;
            this.maxPrice = maxPrice;
            this.arrivalQuintals = arrivalQuintals;
            this.variety = variety;
        }

        public LocalDate getDate() { return date; }
        public void setDate(LocalDate date) { this.date = date; }
        public Double getModalPrice() { return modalPrice; }
        public void setModalPrice(Double modalPrice) { this.modalPrice = modalPrice; }
        public Double getMinPrice() { return minPrice; }
        public void setMinPrice(Double minPrice) { this.minPrice = minPrice; }
        public Double getMaxPrice() { return maxPrice; }
        public void setMaxPrice(Double maxPrice) { this.maxPrice = maxPrice; }
        public Double getArrivalQuintals() { return arrivalQuintals; }
        public void setArrivalQuintals(Double arrivalQuintals) { this.arrivalQuintals = arrivalQuintals; }
        public String getVariety() { return variety; }
        public void setVariety(String variety) { this.variety = variety; }
    }

    public static class ForecastPointDto {
        private Integer monthOffset;
        private Integer monthNumber;
        private LocalDate date;
        private Double expectedPrice;
        private Double lowEstimate;
        private Double highEstimate;

        public ForecastPointDto() {}

        public ForecastPointDto(Integer monthOffset, Integer monthNumber, LocalDate date, Double expectedPrice, Double lowEstimate, Double highEstimate) {
            this.monthOffset = monthOffset;
            this.monthNumber = monthNumber;
            this.date = date;
            this.expectedPrice = expectedPrice;
            this.lowEstimate = lowEstimate;
            this.highEstimate = highEstimate;
        }

        public Integer getMonthOffset() { return monthOffset; }
        public void setMonthOffset(Integer monthOffset) { this.monthOffset = monthOffset; }
        public Integer getMonthNumber() { return monthNumber; }
        public void setMonthNumber(Integer monthNumber) { this.monthNumber = monthNumber; }
        public LocalDate getDate() { return date; }
        public void setDate(LocalDate date) { this.date = date; }
        public Double getExpectedPrice() { return expectedPrice; }
        public void setExpectedPrice(Double expectedPrice) { this.expectedPrice = expectedPrice; }
        public Double getLowEstimate() { return lowEstimate; }
        public void setLowEstimate(Double lowEstimate) { this.lowEstimate = lowEstimate; }
        public Double getHighEstimate() { return highEstimate; }
        public void setHighEstimate(Double highEstimate) { this.highEstimate = highEstimate; }
    }

    public String getCropName() { return cropName; }
    public void setCropName(String cropName) { this.cropName = cropName; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getMarketName() { return marketName; }
    public void setMarketName(String marketName) { this.marketName = marketName; }
    public String getMarketDistrict() { return marketDistrict; }
    public void setMarketDistrict(String marketDistrict) { this.marketDistrict = marketDistrict; }
    public String getVariety() { return variety; }
    public void setVariety(String variety) { this.variety = variety; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
    public boolean isDataAvailable() { return dataAvailable; }
    public void setDataAvailable(boolean dataAvailable) { this.dataAvailable = dataAvailable; }
    public boolean isSufficientHistory() { return sufficientHistory; }
    public void setSufficientHistory(boolean sufficientHistory) { this.sufficientHistory = sufficientHistory; }
    public boolean isForecastAvailable() { return forecastAvailable; }
    public void setForecastAvailable(boolean forecastAvailable) { this.forecastAvailable = forecastAvailable; }
    public String getForecastLimitationCode() { return forecastLimitationCode; }
    public void setForecastLimitationCode(String forecastLimitationCode) { this.forecastLimitationCode = forecastLimitationCode; }
    public boolean isSeasonalAnalysisAvailable() { return seasonalAnalysisAvailable; }
    public void setSeasonalAnalysisAvailable(boolean seasonalAnalysisAvailable) { this.seasonalAnalysisAvailable = seasonalAnalysisAvailable; }
    public String getSeasonalLimitationCode() { return seasonalLimitationCode; }
    public void setSeasonalLimitationCode(String seasonalLimitationCode) { this.seasonalLimitationCode = seasonalLimitationCode; }
    public String getForecastMethod() { return forecastMethod; }
    public void setForecastMethod(String forecastMethod) { this.forecastMethod = forecastMethod; }
    public LocalDate getEarliestPriceDate() { return earliestPriceDate; }
    public void setEarliestPriceDate(LocalDate earliestPriceDate) { this.earliestPriceDate = earliestPriceDate; }
    public LocalDate getCurrentPriceDate() { return currentPriceDate; }
    public void setCurrentPriceDate(LocalDate currentPriceDate) { this.currentPriceDate = currentPriceDate; }
    public Integer getObservationCount() { return observationCount; }
    public void setObservationCount(Integer observationCount) { this.observationCount = observationCount; }
    public Long getHistorySpanDays() { return historySpanDays; }
    public void setHistorySpanDays(Long historySpanDays) { this.historySpanDays = historySpanDays; }
    public Integer getDistinctYearsCount() { return distinctYearsCount; }
    public void setDistinctYearsCount(Integer distinctYearsCount) { this.distinctYearsCount = distinctYearsCount; }
    public LocalDateTime getLastSyncAt() { return lastSyncAt; }
    public void setLastSyncAt(LocalDateTime lastSyncAt) { this.lastSyncAt = lastSyncAt; }
    public String getSyncStatus() { return syncStatus; }
    public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
    public Double getCurrentPrice() { return currentPrice; }
    public void setCurrentPrice(Double currentPrice) { this.currentPrice = currentPrice; }
    public Double getLatestMinPrice() { return latestMinPrice; }
    public void setLatestMinPrice(Double latestMinPrice) { this.latestMinPrice = latestMinPrice; }
    public Double getLatestMaxPrice() { return latestMaxPrice; }
    public void setLatestMaxPrice(Double latestMaxPrice) { this.latestMaxPrice = latestMaxPrice; }
    public Double getMa7() { return ma7; }
    public void setMa7(Double ma7) { this.ma7 = ma7; }
    public Double getMa30() { return ma30; }
    public void setMa30(Double ma30) { this.ma30 = ma30; }
    public Double getMa60() { return ma60; }
    public void setMa60(Double ma60) { this.ma60 = ma60; }
    public Double getMa90() { return ma90; }
    public void setMa90(Double ma90) { this.ma90 = ma90; }
    public Double getCurrentMonthAverage() { return currentMonthAverage; }
    public void setCurrentMonthAverage(Double currentMonthAverage) { this.currentMonthAverage = currentMonthAverage; }
    public Double getPreviousMonthAverage() { return previousMonthAverage; }
    public void setPreviousMonthAverage(Double previousMonthAverage) { this.previousMonthAverage = previousMonthAverage; }
    public Double getTwoMonthAverage() { return twoMonthAverage; }
    public void setTwoMonthAverage(Double twoMonthAverage) { this.twoMonthAverage = twoMonthAverage; }
    public Double getMonthOverMonthChangePct() { return monthOverMonthChangePct; }
    public void setMonthOverMonthChangePct(Double monthOverMonthChangePct) { this.monthOverMonthChangePct = monthOverMonthChangePct; }
    public Double getHighestRecordedPrice() { return highestRecordedPrice; }
    public void setHighestRecordedPrice(Double highestRecordedPrice) { this.highestRecordedPrice = highestRecordedPrice; }
    public LocalDate getHighestRecordedDate() { return highestRecordedDate; }
    public void setHighestRecordedDate(LocalDate highestRecordedDate) { this.highestRecordedDate = highestRecordedDate; }
    public Double getLowestRecordedPrice() { return lowestRecordedPrice; }
    public void setLowestRecordedPrice(Double lowestRecordedPrice) { this.lowestRecordedPrice = lowestRecordedPrice; }
    public LocalDate getLowestRecordedDate() { return lowestRecordedDate; }
    public void setLowestRecordedDate(LocalDate lowestRecordedDate) { this.lowestRecordedDate = lowestRecordedDate; }
    public Double getPctChangeVs7d() { return pctChangeVs7d; }
    public void setPctChangeVs7d(Double pctChangeVs7d) { this.pctChangeVs7d = pctChangeVs7d; }
    public Double getPctChangeVs30d() { return pctChangeVs30d; }
    public void setPctChangeVs30d(Double pctChangeVs30d) { this.pctChangeVs30d = pctChangeVs30d; }
    public Double getPctChangeVs60d() { return pctChangeVs60d; }
    public void setPctChangeVs60d(Double pctChangeVs60d) { this.pctChangeVs60d = pctChangeVs60d; }
    public Double getPercentageChange() { return percentageChange; }
    public void setPercentageChange(Double percentageChange) { this.percentageChange = percentageChange; }
    public String getPriceStatusCode() { return priceStatusCode; }
    public void setPriceStatusCode(String priceStatusCode) { this.priceStatusCode = priceStatusCode; }
    public String getRecentTrendCode() { return recentTrendCode; }
    public void setRecentTrendCode(String recentTrendCode) { this.recentTrendCode = recentTrendCode; }
    public String getDemandStatusCode() { return demandStatusCode; }
    public void setDemandStatusCode(String demandStatusCode) { this.demandStatusCode = demandStatusCode; }
    public String getSupplyLevel() { return supplyLevel; }
    public void setSupplyLevel(String supplyLevel) { this.supplyLevel = supplyLevel; }
    public Double getArrivalQuintals() { return arrivalQuintals; }
    public void setArrivalQuintals(Double arrivalQuintals) { this.arrivalQuintals = arrivalQuintals; }
    public Integer getPeakSeasonalMonth() { return peakSeasonalMonth; }
    public void setPeakSeasonalMonth(Integer peakSeasonalMonth) { this.peakSeasonalMonth = peakSeasonalMonth; }
    public Integer getLowSeasonalMonth() { return lowSeasonalMonth; }
    public void setLowSeasonalMonth(Integer lowSeasonalMonth) { this.lowSeasonalMonth = lowSeasonalMonth; }
    public Double getSameMonthMultiYearAvg() { return sameMonthMultiYearAvg; }
    public void setSameMonthMultiYearAvg(Double sameMonthMultiYearAvg) { this.sameMonthMultiYearAvg = sameMonthMultiYearAvg; }
    public Double getNextMonthExpectedPrice() { return nextMonthExpectedPrice; }
    public void setNextMonthExpectedPrice(Double nextMonthExpectedPrice) { this.nextMonthExpectedPrice = nextMonthExpectedPrice; }
    public Double getHighestExpectedPrice() { return highestExpectedPrice; }
    public void setHighestExpectedPrice(Double highestExpectedPrice) { this.highestExpectedPrice = highestExpectedPrice; }
    public Integer getHighestMonthIndex() { return highestMonthIndex; }
    public void setHighestMonthIndex(Integer highestMonthIndex) { this.highestMonthIndex = highestMonthIndex; }
    public Double getLowestExpectedPrice() { return lowestExpectedPrice; }
    public void setLowestExpectedPrice(Double lowestExpectedPrice) { this.lowestExpectedPrice = lowestExpectedPrice; }
    public Integer getLowestMonthIndex() { return lowestMonthIndex; }
    public void setLowestMonthIndex(Integer lowestMonthIndex) { this.lowestMonthIndex = lowestMonthIndex; }
    public Double getAverageExpectedPrice() { return averageExpectedPrice; }
    public void setAverageExpectedPrice(Double averageExpectedPrice) { this.averageExpectedPrice = averageExpectedPrice; }
    public Double getForecastLowBound() { return forecastLowBound; }
    public void setForecastLowBound(Double forecastLowBound) { this.forecastLowBound = forecastLowBound; }
    public Double getForecastHighBound() { return forecastHighBound; }
    public void setForecastHighBound(Double forecastHighBound) { this.forecastHighBound = forecastHighBound; }
    public Integer getOpportunityScore() { return opportunityScore; }
    public void setOpportunityScore(Integer opportunityScore) { this.opportunityScore = opportunityScore; }
    public List<PricePointDto> getHistoricalSeries() { return historicalSeries; }
    public void setHistoricalSeries(List<PricePointDto> historicalSeries) { this.historicalSeries = historicalSeries; }
    public List<ForecastPointDto> getForecastSeries() { return forecastSeries; }
    public void setForecastSeries(List<ForecastPointDto> forecastSeries) { this.forecastSeries = forecastSeries; }
}
