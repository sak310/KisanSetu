package com.kisansetu.dto;

import java.util.List;

public class RecommendationResponse {

    private String primaryCrop;
    private String localNameMr;
    private String localNameHi;
    private Double confidenceScore;
    private Double estimatedModalPrice;
    private Double expectedYieldPerAcre;
    private Double estimatedGrossRevenue;
    private String demandOutlook;
    private String riskLevel;
    private String reasoning;
    private List<String> alternativeCrops;

    public RecommendationResponse() {}

    public String getPrimaryCrop() { return primaryCrop; }
    public void setPrimaryCrop(String primaryCrop) { this.primaryCrop = primaryCrop; }

    public String getLocalNameMr() { return localNameMr; }
    public void setLocalNameMr(String localNameMr) { this.localNameMr = localNameMr; }

    public String getLocalNameHi() { return localNameHi; }
    public void setLocalNameHi(String localNameHi) { this.localNameHi = localNameHi; }

    public Double getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(Double confidenceScore) { this.confidenceScore = confidenceScore; }

    public Double getEstimatedModalPrice() { return estimatedModalPrice; }
    public void setEstimatedModalPrice(Double estimatedModalPrice) { this.estimatedModalPrice = estimatedModalPrice; }

    public Double getExpectedYieldPerAcre() { return expectedYieldPerAcre; }
    public void setExpectedYieldPerAcre(Double expectedYieldPerAcre) { this.expectedYieldPerAcre = expectedYieldPerAcre; }

    public Double getEstimatedGrossRevenue() { return estimatedGrossRevenue; }
    public void setEstimatedGrossRevenue(Double estimatedGrossRevenue) { this.estimatedGrossRevenue = estimatedGrossRevenue; }

    public String getDemandOutlook() { return demandOutlook; }
    public void setDemandOutlook(String demandOutlook) { this.demandOutlook = demandOutlook; }

    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }

    public String getReasoning() { return reasoning; }
    public void setReasoning(String reasoning) { this.reasoning = reasoning; }

    public List<String> getAlternativeCrops() { return alternativeCrops; }
    public void setAlternativeCrops(List<String> alternativeCrops) { this.alternativeCrops = alternativeCrops; }
}

