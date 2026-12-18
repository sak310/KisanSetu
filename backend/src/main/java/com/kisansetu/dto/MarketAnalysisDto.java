package com.kisansetu.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class MarketAnalysisDto {

    private String cropName;
    private String stateName;
    private String district;
    private String marketName;
    private String marketDistrict;
    private String variety;
    private String unit = "INR/Quintal";
    private String dataSource;
    private String dataFreshnessStatus;
    private LocalDateTime lastFetchedAt;
    private Boolean arrivalsAvailable;
    private String arrivalUnit;
    private String arrivalLimitationCode;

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

    // Supply & Demand Analysis
    private String demandStatusCode;  // HIGH | MODERATE | LOW | INSUFFICIENT_DATA | UNAVAILABLE
    private Boolean demandIsEstimated;
    private String demandReasonCode;  // PRICE_TREND_UP | PRICE_TREND_STABLE | PRICE_TREND_DOWN | INSUFFICIENT_PRICE_HISTORY
    private Double demandPriceChangePct;
    private String demandComparisonBasis; // LATEST_VS_30D_AVG | LATEST_VS_PREV_MONTH | LATEST_VS_7D_AVG | INSUFFICIENT_DATA
    private String supplyLevel;
    private Double arrivalQuintals;
    private Double avgArrival7d;
    private Double avgArrival30d;
    private Double prevMonthAvgArrival;
    private Double supplyChangePct;
    private String supplyStatusCode;  // INCREASING | DECREASING | STABLE | INSUFFICIENT_DATA

    // Target Harvest Window Market Alignment
    private Integer harvestMonth;
    private LocalDate harvestDateEstimated;
    private Double harvestMonthHistoricalAvgPrice;
    private Double harvestMonthExpectedPrice;
    private Double harvestMonthExpectedLow;
    private Double harvestMonthExpectedHigh;
    private Double harvestMonthHistoricalArrivals;
    private String expectedHarvestSupplyCode;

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

    // 5-Year Historical Warehouse, YoY & Chronological Evaluation Metrics (Phases 6, 7, 10)
    private String historicalYearRange;
    private Integer currentYearRecordCount;
    private Double yoyPriceChangePct;
    private Double priceVolatilityPct;

    private Boolean evaluationAvailable;
    private String evaluationSplitDescription;
    private Integer evaluationSampleCount;
    private Double evaluationMae;
    private Double evaluationRmse;
    private Double evaluationMapePct;
    private Double evaluationR2;

    private Boolean supplyForecastAvailable;
    private String supplyForecastMethod;
    private String supplyConfidenceCode;
    private List<SupplyForecastPointDto> supplyForecastSeries;

    // District Historical Production Context (DES APY Integration - Phase 8/9)
    private Double districtAvgYieldKgHa;
    private Double districtLatestProductionTonnes;
    private String districtProductionYear;
    private String districtProductionSource;

    // Multi-Factor Python ML & Regional Supply Integration
    private Boolean mlUsed;
    private String mlModelName;
    private String mlModelScope;
    private String mlModelVersion;
    private String mlDatasetVersion;
    private Double mlR2;
    private Double mlTestMae;
    private Double mlTestRmse;
    private Double mlConfidenceScore;
    private String mlExplanation;
    private Double estimatedDistrictSupplyTonnes;
    private Double estimatedDistrictYieldKgHa;
    private String expectedSupplySignal;
    private Double weatherRainfallDeviationPct;
    private Integer confirmedFarmerPlanCount;
    private Double confirmedFarmerPlanAcres;
    private Double confirmedFarmerPlanTonnes;

    private List<YearlySummaryDto> yearSummaries;
    private List<MarketComparisonRowDto> marketComparisons;

    public String getStateName() { return stateName; }
    public void setStateName(String stateName) { this.stateName = stateName; }
    public String getDataFreshnessStatus() { return dataFreshnessStatus; }
    public void setDataFreshnessStatus(String dataFreshnessStatus) { this.dataFreshnessStatus = dataFreshnessStatus; }
    public LocalDateTime getLastFetchedAt() { return lastFetchedAt; }
    public void setLastFetchedAt(LocalDateTime lastFetchedAt) { this.lastFetchedAt = lastFetchedAt; }
    public Boolean getArrivalsAvailable() { return arrivalsAvailable; }
    public void setArrivalsAvailable(Boolean arrivalsAvailable) { this.arrivalsAvailable = arrivalsAvailable; }
    public String getArrivalUnit() { return arrivalUnit; }
    public void setArrivalUnit(String arrivalUnit) { this.arrivalUnit = arrivalUnit; }
    public String getArrivalLimitationCode() { return arrivalLimitationCode; }
    public void setArrivalLimitationCode(String arrivalLimitationCode) { this.arrivalLimitationCode = arrivalLimitationCode; }
    public List<MarketComparisonRowDto> getMarketComparisons() { return marketComparisons; }
    public void setMarketComparisons(List<MarketComparisonRowDto> marketComparisons) { this.marketComparisons = marketComparisons; }

    public static class MarketComparisonRowDto {
        private String state;
        private String district;
        private String mandiName;
        private String variety;
        private String grade;
        private LocalDate arrivalDate;
        private Boolean liveToday;
        private Double minPrice;
        private Double maxPrice;
        private Double modalPrice;
        private String priceUnit = "INR/Quintal";
        private Double arrivalQuantity;
        private String arrivalUnit;
        private String dataSource;
        private LocalDateTime lastFetchedAt;

        public String getState() { return state; }
        public void setState(String state) { this.state = state; }
        public String getDistrict() { return district; }
        public void setDistrict(String district) { this.district = district; }
        public String getMandiName() { return mandiName; }
        public void setMandiName(String mandiName) { this.mandiName = mandiName; }
        public String getVariety() { return variety; }
        public void setVariety(String variety) { this.variety = variety; }
        public String getGrade() { return grade; }
        public void setGrade(String grade) { this.grade = grade; }
        public LocalDate getArrivalDate() { return arrivalDate; }
        public void setArrivalDate(LocalDate arrivalDate) { this.arrivalDate = arrivalDate; }
        public Boolean getLiveToday() { return liveToday; }
        public void setLiveToday(Boolean liveToday) { this.liveToday = liveToday; }
        public Double getMinPrice() { return minPrice; }
        public void setMinPrice(Double minPrice) { this.minPrice = minPrice; }
        public Double getMaxPrice() { return maxPrice; }
        public void setMaxPrice(Double maxPrice) { this.maxPrice = maxPrice; }
        public Double getModalPrice() { return modalPrice; }
        public void setModalPrice(Double modalPrice) { this.modalPrice = modalPrice; }
        public String getPriceUnit() { return priceUnit; }
        public void setPriceUnit(String priceUnit) { this.priceUnit = priceUnit; }
        public Double getArrivalQuantity() { return arrivalQuantity; }
        public void setArrivalQuantity(Double arrivalQuantity) { this.arrivalQuantity = arrivalQuantity; }
        public String getArrivalUnit() { return arrivalUnit; }
        public void setArrivalUnit(String arrivalUnit) { this.arrivalUnit = arrivalUnit; }
        public String getDataSource() { return dataSource; }
        public void setDataSource(String dataSource) { this.dataSource = dataSource; }
        public LocalDateTime getLastFetchedAt() { return lastFetchedAt; }
        public void setLastFetchedAt(LocalDateTime lastFetchedAt) { this.lastFetchedAt = lastFetchedAt; }
    }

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
    public Boolean getDemandIsEstimated() { return demandIsEstimated; }
    public void setDemandIsEstimated(Boolean demandIsEstimated) { this.demandIsEstimated = demandIsEstimated; }
    public String getDemandReasonCode() { return demandReasonCode; }
    public void setDemandReasonCode(String demandReasonCode) { this.demandReasonCode = demandReasonCode; }
    public Double getDemandPriceChangePct() { return demandPriceChangePct; }
    public void setDemandPriceChangePct(Double demandPriceChangePct) { this.demandPriceChangePct = demandPriceChangePct; }
    public String getDemandComparisonBasis() { return demandComparisonBasis; }
    public void setDemandComparisonBasis(String demandComparisonBasis) { this.demandComparisonBasis = demandComparisonBasis; }
    public String getSupplyLevel() { return supplyLevel; }
    public void setSupplyLevel(String supplyLevel) { this.supplyLevel = supplyLevel; }
    public Double getArrivalQuintals() { return arrivalQuintals; }
    public void setArrivalQuintals(Double arrivalQuintals) { this.arrivalQuintals = arrivalQuintals; }
    public Double getAvgArrival7d() { return avgArrival7d; }
    public void setAvgArrival7d(Double avgArrival7d) { this.avgArrival7d = avgArrival7d; }
    public Double getAvgArrival30d() { return avgArrival30d; }
    public void setAvgArrival30d(Double avgArrival30d) { this.avgArrival30d = avgArrival30d; }
    public Double getPrevMonthAvgArrival() { return prevMonthAvgArrival; }
    public void setPrevMonthAvgArrival(Double prevMonthAvgArrival) { this.prevMonthAvgArrival = prevMonthAvgArrival; }
    public Double getSupplyChangePct() { return supplyChangePct; }
    public void setSupplyChangePct(Double supplyChangePct) { this.supplyChangePct = supplyChangePct; }
    public String getSupplyStatusCode() { return supplyStatusCode; }
    public void setSupplyStatusCode(String supplyStatusCode) { this.supplyStatusCode = supplyStatusCode; }
    public Integer getHarvestMonth() { return harvestMonth; }
    public void setHarvestMonth(Integer harvestMonth) { this.harvestMonth = harvestMonth; }
    public LocalDate getHarvestDateEstimated() { return harvestDateEstimated; }
    public void setHarvestDateEstimated(LocalDate harvestDateEstimated) { this.harvestDateEstimated = harvestDateEstimated; }
    public Double getHarvestMonthHistoricalAvgPrice() { return harvestMonthHistoricalAvgPrice; }
    public void setHarvestMonthHistoricalAvgPrice(Double harvestMonthHistoricalAvgPrice) { this.harvestMonthHistoricalAvgPrice = harvestMonthHistoricalAvgPrice; }
    public Double getHarvestMonthExpectedPrice() { return harvestMonthExpectedPrice; }
    public void setHarvestMonthExpectedPrice(Double harvestMonthExpectedPrice) { this.harvestMonthExpectedPrice = harvestMonthExpectedPrice; }
    public Double getHarvestMonthExpectedLow() { return harvestMonthExpectedLow; }
    public void setHarvestMonthExpectedLow(Double harvestMonthExpectedLow) { this.harvestMonthExpectedLow = harvestMonthExpectedLow; }
    public Double getHarvestMonthExpectedHigh() { return harvestMonthExpectedHigh; }
    public void setHarvestMonthExpectedHigh(Double harvestMonthExpectedHigh) { this.harvestMonthExpectedHigh = harvestMonthExpectedHigh; }
    public Double getHarvestMonthHistoricalArrivals() { return harvestMonthHistoricalArrivals; }
    public void setHarvestMonthHistoricalArrivals(Double harvestMonthHistoricalArrivals) { this.harvestMonthHistoricalArrivals = harvestMonthHistoricalArrivals; }
    public String getExpectedHarvestSupplyCode() { return expectedHarvestSupplyCode; }
    public void setExpectedHarvestSupplyCode(String expectedHarvestSupplyCode) { this.expectedHarvestSupplyCode = expectedHarvestSupplyCode; }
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

    public String getHistoricalYearRange() { return historicalYearRange; }
    public void setHistoricalYearRange(String historicalYearRange) { this.historicalYearRange = historicalYearRange; }
    public Integer getCurrentYearRecordCount() { return currentYearRecordCount; }
    public void setCurrentYearRecordCount(Integer currentYearRecordCount) { this.currentYearRecordCount = currentYearRecordCount; }
    public Double getYoyPriceChangePct() { return yoyPriceChangePct; }
    public void setYoyPriceChangePct(Double yoyPriceChangePct) { this.yoyPriceChangePct = yoyPriceChangePct; }
    public Double getPriceVolatilityPct() { return priceVolatilityPct; }
    public void setPriceVolatilityPct(Double priceVolatilityPct) { this.priceVolatilityPct = priceVolatilityPct; }
    public Boolean getEvaluationAvailable() { return evaluationAvailable; }
    public void setEvaluationAvailable(Boolean evaluationAvailable) { this.evaluationAvailable = evaluationAvailable; }
    public String getEvaluationSplitDescription() { return evaluationSplitDescription; }
    public void setEvaluationSplitDescription(String evaluationSplitDescription) { this.evaluationSplitDescription = evaluationSplitDescription; }
    public Integer getEvaluationSampleCount() { return evaluationSampleCount; }
    public void setEvaluationSampleCount(Integer evaluationSampleCount) { this.evaluationSampleCount = evaluationSampleCount; }
    public Double getEvaluationMae() { return evaluationMae; }
    public void setEvaluationMae(Double evaluationMae) { this.evaluationMae = evaluationMae; }
    public Double getEvaluationRmse() { return evaluationRmse; }
    public void setEvaluationRmse(Double evaluationRmse) { this.evaluationRmse = evaluationRmse; }
    public Double getEvaluationMapePct() { return evaluationMapePct; }
    public void setEvaluationMapePct(Double evaluationMapePct) { this.evaluationMapePct = evaluationMapePct; }
    public Double getEvaluationR2() { return evaluationR2; }
    public void setEvaluationR2(Double evaluationR2) { this.evaluationR2 = evaluationR2; }
    public Boolean getSupplyForecastAvailable() { return supplyForecastAvailable; }
    public void setSupplyForecastAvailable(Boolean supplyForecastAvailable) { this.supplyForecastAvailable = supplyForecastAvailable; }
    public String getSupplyForecastMethod() { return supplyForecastMethod; }
    public void setSupplyForecastMethod(String supplyForecastMethod) { this.supplyForecastMethod = supplyForecastMethod; }
    public String getSupplyConfidenceCode() { return supplyConfidenceCode; }
    public void setSupplyConfidenceCode(String supplyConfidenceCode) { this.supplyConfidenceCode = supplyConfidenceCode; }
    public List<SupplyForecastPointDto> getSupplyForecastSeries() { return supplyForecastSeries; }
    public void setSupplyForecastSeries(List<SupplyForecastPointDto> supplyForecastSeries) { this.supplyForecastSeries = supplyForecastSeries; }
    public Double getDistrictAvgYieldKgHa() { return districtAvgYieldKgHa; }
    public void setDistrictAvgYieldKgHa(Double districtAvgYieldKgHa) { this.districtAvgYieldKgHa = districtAvgYieldKgHa; }
    public Double getDistrictLatestProductionTonnes() { return districtLatestProductionTonnes; }
    public void setDistrictLatestProductionTonnes(Double districtLatestProductionTonnes) { this.districtLatestProductionTonnes = districtLatestProductionTonnes; }
    public String getDistrictProductionYear() { return districtProductionYear; }
    public void setDistrictProductionYear(String districtProductionYear) { this.districtProductionYear = districtProductionYear; }
    public String getDistrictProductionSource() { return districtProductionSource; }
    public void setDistrictProductionSource(String districtProductionSource) { this.districtProductionSource = districtProductionSource; }
    public List<YearlySummaryDto> getYearSummaries() { return yearSummaries; }
    public void setYearSummaries(List<YearlySummaryDto> yearSummaries) { this.yearSummaries = yearSummaries; }

    public Boolean getMlUsed() { return mlUsed; }
    public void setMlUsed(Boolean mlUsed) { this.mlUsed = mlUsed; }
    public String getMlModelName() { return mlModelName; }
    public void setMlModelName(String mlModelName) { this.mlModelName = mlModelName; }
    public String getMlModelScope() { return mlModelScope; }
    public void setMlModelScope(String mlModelScope) { this.mlModelScope = mlModelScope; }
    public String getMlModelVersion() { return mlModelVersion; }
    public void setMlModelVersion(String mlModelVersion) { this.mlModelVersion = mlModelVersion; }
    public String getMlDatasetVersion() { return mlDatasetVersion; }
    public void setMlDatasetVersion(String mlDatasetVersion) { this.mlDatasetVersion = mlDatasetVersion; }
    public Double getMlR2() { return mlR2; }
    public void setMlR2(Double mlR2) { this.mlR2 = mlR2; }
    public Double getMlTestMae() { return mlTestMae; }
    public void setMlTestMae(Double mlTestMae) { this.mlTestMae = mlTestMae; }
    public Double getMlTestRmse() { return mlTestRmse; }
    public void setMlTestRmse(Double mlTestRmse) { this.mlTestRmse = mlTestRmse; }
    public Double getMlConfidenceScore() { return mlConfidenceScore; }
    public void setMlConfidenceScore(Double mlConfidenceScore) { this.mlConfidenceScore = mlConfidenceScore; }
    public String getMlExplanation() { return mlExplanation; }
    public void setMlExplanation(String mlExplanation) { this.mlExplanation = mlExplanation; }
    public Double getEstimatedDistrictSupplyTonnes() { return estimatedDistrictSupplyTonnes; }
    public void setEstimatedDistrictSupplyTonnes(Double estimatedDistrictSupplyTonnes) { this.estimatedDistrictSupplyTonnes = estimatedDistrictSupplyTonnes; }
    public Double getEstimatedDistrictYieldKgHa() { return estimatedDistrictYieldKgHa; }
    public void setEstimatedDistrictYieldKgHa(Double estimatedDistrictYieldKgHa) { this.estimatedDistrictYieldKgHa = estimatedDistrictYieldKgHa; }
    public String getExpectedSupplySignal() { return expectedSupplySignal; }
    public void setExpectedSupplySignal(String expectedSupplySignal) { this.expectedSupplySignal = expectedSupplySignal; }
    public Double getWeatherRainfallDeviationPct() { return weatherRainfallDeviationPct; }
    public void setWeatherRainfallDeviationPct(Double weatherRainfallDeviationPct) { this.weatherRainfallDeviationPct = weatherRainfallDeviationPct; }
    public Integer getConfirmedFarmerPlanCount() { return confirmedFarmerPlanCount; }
    public void setConfirmedFarmerPlanCount(Integer confirmedFarmerPlanCount) { this.confirmedFarmerPlanCount = confirmedFarmerPlanCount; }
    public Double getConfirmedFarmerPlanAcres() { return confirmedFarmerPlanAcres; }
    public void setConfirmedFarmerPlanAcres(Double confirmedFarmerPlanAcres) { this.confirmedFarmerPlanAcres = confirmedFarmerPlanAcres; }
    public Double getConfirmedFarmerPlanTonnes() { return confirmedFarmerPlanTonnes; }
    public void setConfirmedFarmerPlanTonnes(Double confirmedFarmerPlanTonnes) { this.confirmedFarmerPlanTonnes = confirmedFarmerPlanTonnes; }

    public static class YearlySummaryDto {
        private Integer year;
        private Boolean currentYear;
        private Integer recordCount;
        private Double avgModalPrice;
        private Double minModalPrice;
        private Double maxModalPrice;
        private Double avgArrivalQuintals;
        private Integer reportedMonthsCount;
        private List<Integer> missingMonths;

        public Integer getYear() { return year; }
        public void setYear(Integer year) { this.year = year; }
        public Boolean getCurrentYear() { return currentYear; }
        public void setCurrentYear(Boolean currentYear) { this.currentYear = currentYear; }
        public Integer getRecordCount() { return recordCount; }
        public void setRecordCount(Integer recordCount) { this.recordCount = recordCount; }
        public Double getAvgModalPrice() { return avgModalPrice; }
        public void setAvgModalPrice(Double avgModalPrice) { this.avgModalPrice = avgModalPrice; }
        public Double getMinModalPrice() { return minModalPrice; }
        public void setMinModalPrice(Double minModalPrice) { this.minModalPrice = minModalPrice; }
        public Double getMaxModalPrice() { return maxModalPrice; }
        public void setMaxModalPrice(Double maxModalPrice) { this.maxModalPrice = maxModalPrice; }
        public Double getAvgArrivalQuintals() { return avgArrivalQuintals; }
        public void setAvgArrivalQuintals(Double avgArrivalQuintals) { this.avgArrivalQuintals = avgArrivalQuintals; }
        public Integer getReportedMonthsCount() { return reportedMonthsCount; }
        public void setReportedMonthsCount(Integer reportedMonthsCount) { this.reportedMonthsCount = reportedMonthsCount; }
        public List<Integer> getMissingMonths() { return missingMonths; }
        public void setMissingMonths(List<Integer> missingMonths) { this.missingMonths = missingMonths; }
    }

    public static class SupplyForecastPointDto {
        private Integer monthOffset;
        private Integer monthNumber;
        private LocalDate date;
        private Double expectedArrivalQuintals;
        private Double lowArrivalQuintals;
        private Double highArrivalQuintals;
        private String unit = "Quintal";

        public Integer getMonthOffset() { return monthOffset; }
        public void setMonthOffset(Integer monthOffset) { this.monthOffset = monthOffset; }
        public Integer getMonthNumber() { return monthNumber; }
        public void setMonthNumber(Integer monthNumber) { this.monthNumber = monthNumber; }
        public LocalDate getDate() { return date; }
        public void setDate(LocalDate date) { this.date = date; }
        public Double getExpectedArrivalQuintals() { return expectedArrivalQuintals; }
        public void setExpectedArrivalQuintals(Double expectedArrivalQuintals) { this.expectedArrivalQuintals = expectedArrivalQuintals; }
        public Double getLowArrivalQuintals() { return lowArrivalQuintals; }
        public void setLowArrivalQuintals(Double lowArrivalQuintals) { this.lowArrivalQuintals = lowArrivalQuintals; }
        public Double getHighArrivalQuintals() { return highArrivalQuintals; }
        public void setHighArrivalQuintals(Double highArrivalQuintals) { this.highArrivalQuintals = highArrivalQuintals; }
        public String getUnit() { return unit; }
        public void setUnit(String unit) { this.unit = unit; }
    }
}
