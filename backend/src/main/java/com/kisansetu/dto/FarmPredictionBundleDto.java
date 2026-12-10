package com.kisansetu.dto;

import com.kisansetu.service.WeatherService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class FarmPredictionBundleDto {

    private FarmDto farmProfile;
    private WeatherService.DistrictWeather weather;
    private LocalDateTime calculatedAt;
    private List<String> changedParameters;
    private List<String> affectedModules;
    private Map<String, Object> parametersUsed;
    private List<FarmImpactItem> farmProfileImpacts;
    private List<String> missingDataNotices;
    private List<CropSuitabilityItem> recommendations;
    private CropSuitabilityItem currentCropAssessment;
    private MarketAnalysisDto currentCropMarketAnalysis;

    public static class FarmImpactItem {
        private String parameterKey;
        private String statusCode; // POSITIVE | CAUTION | LIMITING | INFO
        private String messageCode;
        private Map<String, Object> params;

        public FarmImpactItem() {}

        public FarmImpactItem(String parameterKey, String statusCode, String messageCode, Map<String, Object> params) {
            this.parameterKey = parameterKey;
            this.statusCode = statusCode;
            this.messageCode = messageCode;
            this.params = params;
        }

        public String getParameterKey() { return parameterKey; }
        public void setParameterKey(String parameterKey) { this.parameterKey = parameterKey; }
        public String getStatusCode() { return statusCode; }
        public void setStatusCode(String statusCode) { this.statusCode = statusCode; }
        public String getMessageCode() { return messageCode; }
        public void setMessageCode(String messageCode) { this.messageCode = messageCode; }
        public Map<String, Object> getParams() { return params; }
        public void setParams(Map<String, Object> params) { this.params = params; }
    }

    public static class CropSuitabilityItem {
        private String cropName;
        private String localNameMr;
        private String localNameHi;
        private String imageFile;

        private Double suitabilityScore;
        private String suitabilityStatus; // BEST_MATCH | HIGHLY_SUITABLE | MODERATELY_SUITABLE | NOT_SUITABLE
        private String soilCompatibility; // HIGH | MODERATE | LOW
        private String soilReasonCode;
        private String waterCompatibility; // HIGH | MODERATE | LOW
        private String waterReasonCode;
        private String climateCompatibility; // HIGH | MODERATE | LOW
        private String climateReasonCode;
        private String rotationAdviceCode;
        private Boolean preferredCrop;

        private Integer cultivationDurationDays;
        private Double cultivationDurationMonths;
        private Double expectedYieldPerAcreMin;
        private Double expectedYieldPerAcreMax;
        private Double expectedTotalYieldMin;
        private Double expectedTotalYieldMax;
        private Double estimatedCostPerAcre;
        private Double estimatedTotalCost;

        private LocalDate expectedHarvestDate;
        private Integer expectedHarvestMonth;

        private Double expectedPriceLow;
        private Double expectedPriceHigh;
        private Double expectedModalPrice;
        private Boolean priceDataAvailable;
        private Boolean forecastAvailable;
        private String marketName;
        private LocalDate marketDataDate;
        private String priceTrendCode;
        private String supplyStatusCode;
        private String demandStatusCode;
        private Boolean unfavorableMarket;
        private String marketWarningCode;

        private Double estimatedGrossRevenueMin;
        private Double estimatedGrossRevenueMax;
        private Double estimatedNetProfitMin;
        private Double estimatedNetProfitMax;
        private Double estimatedNetProfitMid;

        private Double combinedRankScore;

        private Double historicalDistrictProductionTonnes;
        private Double historicalDistrictAvgYieldKgHa;
        private Double historicalDistrictAreaHa;
        private String historicalProductionYear;
        private String historicalProductionSource;

        public String getCropName() { return cropName; }
        public void setCropName(String cropName) { this.cropName = cropName; }
        public String getLocalNameMr() { return localNameMr; }
        public void setLocalNameMr(String localNameMr) { this.localNameMr = localNameMr; }
        public String getLocalNameHi() { return localNameHi; }
        public void setLocalNameHi(String localNameHi) { this.localNameHi = localNameHi; }
        public String getImageFile() { return imageFile; }
        public void setImageFile(String imageFile) { this.imageFile = imageFile; }
        public Double getSuitabilityScore() { return suitabilityScore; }
        public void setSuitabilityScore(Double suitabilityScore) { this.suitabilityScore = suitabilityScore; }
        public String getSuitabilityStatus() { return suitabilityStatus; }
        public void setSuitabilityStatus(String suitabilityStatus) { this.suitabilityStatus = suitabilityStatus; }
        public String getSoilCompatibility() { return soilCompatibility; }
        public void setSoilCompatibility(String soilCompatibility) { this.soilCompatibility = soilCompatibility; }
        public String getSoilReasonCode() { return soilReasonCode; }
        public void setSoilReasonCode(String soilReasonCode) { this.soilReasonCode = soilReasonCode; }
        public String getWaterCompatibility() { return waterCompatibility; }
        public void setWaterCompatibility(String waterCompatibility) { this.waterCompatibility = waterCompatibility; }
        public String getWaterReasonCode() { return waterReasonCode; }
        public void setWaterReasonCode(String waterReasonCode) { this.waterReasonCode = waterReasonCode; }
        public String getClimateCompatibility() { return climateCompatibility; }
        public void setClimateCompatibility(String climateCompatibility) { this.climateCompatibility = climateCompatibility; }
        public String getClimateReasonCode() { return climateReasonCode; }
        public void setClimateReasonCode(String climateReasonCode) { this.climateReasonCode = climateReasonCode; }
        public String getRotationAdviceCode() { return rotationAdviceCode; }
        public void setRotationAdviceCode(String rotationAdviceCode) { this.rotationAdviceCode = rotationAdviceCode; }
        public Boolean getPreferredCrop() { return preferredCrop; }
        public void setPreferredCrop(Boolean preferredCrop) { this.preferredCrop = preferredCrop; }
        public Integer getCultivationDurationDays() { return cultivationDurationDays; }
        public void setCultivationDurationDays(Integer cultivationDurationDays) { this.cultivationDurationDays = cultivationDurationDays; }
        public Double getCultivationDurationMonths() { return cultivationDurationMonths; }
        public void setCultivationDurationMonths(Double cultivationDurationMonths) { this.cultivationDurationMonths = cultivationDurationMonths; }
        public Double getExpectedYieldPerAcreMin() { return expectedYieldPerAcreMin; }
        public void setExpectedYieldPerAcreMin(Double expectedYieldPerAcreMin) { this.expectedYieldPerAcreMin = expectedYieldPerAcreMin; }
        public Double getExpectedYieldPerAcreMax() { return expectedYieldPerAcreMax; }
        public void setExpectedYieldPerAcreMax(Double expectedYieldPerAcreMax) { this.expectedYieldPerAcreMax = expectedYieldPerAcreMax; }
        public Double getExpectedTotalYieldMin() { return expectedTotalYieldMin; }
        public void setExpectedTotalYieldMin(Double expectedTotalYieldMin) { this.expectedTotalYieldMin = expectedTotalYieldMin; }
        public Double getExpectedTotalYieldMax() { return expectedTotalYieldMax; }
        public void setExpectedTotalYieldMax(Double expectedTotalYieldMax) { this.expectedTotalYieldMax = expectedTotalYieldMax; }
        public Double getEstimatedCostPerAcre() { return estimatedCostPerAcre; }
        public void setEstimatedCostPerAcre(Double estimatedCostPerAcre) { this.estimatedCostPerAcre = estimatedCostPerAcre; }
        public Double getEstimatedTotalCost() { return estimatedTotalCost; }
        public void setEstimatedTotalCost(Double estimatedTotalCost) { this.estimatedTotalCost = estimatedTotalCost; }
        public LocalDate getExpectedHarvestDate() { return expectedHarvestDate; }
        public void setExpectedHarvestDate(LocalDate expectedHarvestDate) { this.expectedHarvestDate = expectedHarvestDate; }
        public Integer getExpectedHarvestMonth() { return expectedHarvestMonth; }
        public void setExpectedHarvestMonth(Integer expectedHarvestMonth) { this.expectedHarvestMonth = expectedHarvestMonth; }
        public Double getExpectedPriceLow() { return expectedPriceLow; }
        public void setExpectedPriceLow(Double expectedPriceLow) { this.expectedPriceLow = expectedPriceLow; }
        public Double getExpectedPriceHigh() { return expectedPriceHigh; }
        public void setExpectedPriceHigh(Double expectedPriceHigh) { this.expectedPriceHigh = expectedPriceHigh; }
        public Double getExpectedModalPrice() { return expectedModalPrice; }
        public void setExpectedModalPrice(Double expectedModalPrice) { this.expectedModalPrice = expectedModalPrice; }
        public Boolean getPriceDataAvailable() { return priceDataAvailable; }
        public void setPriceDataAvailable(Boolean priceDataAvailable) { this.priceDataAvailable = priceDataAvailable; }
        public Boolean getForecastAvailable() { return forecastAvailable; }
        public void setForecastAvailable(Boolean forecastAvailable) { this.forecastAvailable = forecastAvailable; }
        public String getMarketName() { return marketName; }
        public void setMarketName(String marketName) { this.marketName = marketName; }
        public LocalDate getMarketDataDate() { return marketDataDate; }
        public void setMarketDataDate(LocalDate marketDataDate) { this.marketDataDate = marketDataDate; }
        public String getPriceTrendCode() { return priceTrendCode; }
        public void setPriceTrendCode(String priceTrendCode) { this.priceTrendCode = priceTrendCode; }
        public String getSupplyStatusCode() { return supplyStatusCode; }
        public void setSupplyStatusCode(String supplyStatusCode) { this.supplyStatusCode = supplyStatusCode; }
        public String getDemandStatusCode() { return demandStatusCode; }
        public void setDemandStatusCode(String demandStatusCode) { this.demandStatusCode = demandStatusCode; }
        public Boolean getUnfavorableMarket() { return unfavorableMarket; }
        public void setUnfavorableMarket(Boolean unfavorableMarket) { this.unfavorableMarket = unfavorableMarket; }
        public String getMarketWarningCode() { return marketWarningCode; }
        public void setMarketWarningCode(String marketWarningCode) { this.marketWarningCode = marketWarningCode; }
        public Double getEstimatedGrossRevenueMin() { return estimatedGrossRevenueMin; }
        public void setEstimatedGrossRevenueMin(Double estimatedGrossRevenueMin) { this.estimatedGrossRevenueMin = estimatedGrossRevenueMin; }
        public Double getEstimatedGrossRevenueMax() { return estimatedGrossRevenueMax; }
        public void setEstimatedGrossRevenueMax(Double estimatedGrossRevenueMax) { this.estimatedGrossRevenueMax = estimatedGrossRevenueMax; }
        public Double getEstimatedNetProfitMin() { return estimatedNetProfitMin; }
        public void setEstimatedNetProfitMin(Double estimatedNetProfitMin) { this.estimatedNetProfitMin = estimatedNetProfitMin; }
        public Double getEstimatedNetProfitMax() { return estimatedNetProfitMax; }
        public void setEstimatedNetProfitMax(Double estimatedNetProfitMax) { this.estimatedNetProfitMax = estimatedNetProfitMax; }
        public Double getEstimatedNetProfitMid() { return estimatedNetProfitMid; }
        public void setEstimatedNetProfitMid(Double estimatedNetProfitMid) { this.estimatedNetProfitMid = estimatedNetProfitMid; }
        public Double getCombinedRankScore() { return combinedRankScore; }
        public void setCombinedRankScore(Double combinedRankScore) { this.combinedRankScore = combinedRankScore; }

        public Double getHistoricalDistrictProductionTonnes() { return historicalDistrictProductionTonnes; }
        public void setHistoricalDistrictProductionTonnes(Double historicalDistrictProductionTonnes) { this.historicalDistrictProductionTonnes = historicalDistrictProductionTonnes; }
        public Double getHistoricalDistrictAvgYieldKgHa() { return historicalDistrictAvgYieldKgHa; }
        public void setHistoricalDistrictAvgYieldKgHa(Double historicalDistrictAvgYieldKgHa) { this.historicalDistrictAvgYieldKgHa = historicalDistrictAvgYieldKgHa; }
        public Double getHistoricalDistrictAreaHa() { return historicalDistrictAreaHa; }
        public void setHistoricalDistrictAreaHa(Double historicalDistrictAreaHa) { this.historicalDistrictAreaHa = historicalDistrictAreaHa; }
        public String getHistoricalProductionYear() { return historicalProductionYear; }
        public void setHistoricalProductionYear(String historicalProductionYear) { this.historicalProductionYear = historicalProductionYear; }
        public String getHistoricalProductionSource() { return historicalProductionSource; }
        public void setHistoricalProductionSource(String historicalProductionSource) { this.historicalProductionSource = historicalProductionSource; }
    }

    public FarmDto getFarmProfile() { return farmProfile; }
    public void setFarmProfile(FarmDto farmProfile) { this.farmProfile = farmProfile; }
    public WeatherService.DistrictWeather getWeather() { return weather; }
    public void setWeather(WeatherService.DistrictWeather weather) { this.weather = weather; }
    public LocalDateTime getCalculatedAt() { return calculatedAt; }
    public void setCalculatedAt(LocalDateTime calculatedAt) { this.calculatedAt = calculatedAt; }
    public List<String> getChangedParameters() { return changedParameters; }
    public void setChangedParameters(List<String> changedParameters) { this.changedParameters = changedParameters; }
    public List<String> getAffectedModules() { return affectedModules; }
    public void setAffectedModules(List<String> affectedModules) { this.affectedModules = affectedModules; }
    public Map<String, Object> getParametersUsed() { return parametersUsed; }
    public void setParametersUsed(Map<String, Object> parametersUsed) { this.parametersUsed = parametersUsed; }
    public List<FarmImpactItem> getFarmProfileImpacts() { return farmProfileImpacts; }
    public void setFarmProfileImpacts(List<FarmImpactItem> farmProfileImpacts) { this.farmProfileImpacts = farmProfileImpacts; }
    public List<String> getMissingDataNotices() { return missingDataNotices; }
    public void setMissingDataNotices(List<String> missingDataNotices) { this.missingDataNotices = missingDataNotices; }
    public List<CropSuitabilityItem> getRecommendations() { return recommendations; }
    public void setRecommendations(List<CropSuitabilityItem> recommendations) { this.recommendations = recommendations; }
    public CropSuitabilityItem getCurrentCropAssessment() { return currentCropAssessment; }
    public void setCurrentCropAssessment(CropSuitabilityItem currentCropAssessment) { this.currentCropAssessment = currentCropAssessment; }
    public MarketAnalysisDto getCurrentCropMarketAnalysis() { return currentCropMarketAnalysis; }
    public void setCurrentCropMarketAnalysis(MarketAnalysisDto currentCropMarketAnalysis) { this.currentCropMarketAnalysis = currentCropMarketAnalysis; }
}

