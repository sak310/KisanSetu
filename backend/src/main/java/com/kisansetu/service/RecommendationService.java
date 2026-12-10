package com.kisansetu.service;

import com.kisansetu.dto.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class RecommendationService implements MlPredictionService {

    @Autowired
    private MarketService marketService;

    @Autowired
    private FarmService farmService;

    @Autowired
    private CropRecommendationEngineService recommendationEngineService;

    @Override
    public Double predictCropPrice(String crop, String district, int forecastMonths) {
        int horizon = Math.max(1, Math.min(6, forecastMonths));
        MarketAnalysisDto analysis = marketService.analyzeCropMarket(crop, district, horizon);
        if (analysis != null && analysis.isForecastAvailable()
                && analysis.getForecastSeries() != null && !analysis.getForecastSeries().isEmpty()) {
            return analysis.getForecastSeries().get(analysis.getForecastSeries().size() - 1).getExpectedPrice();
        }
        return null;
    }

    @Override
    public RecommendationResponse recommendCrops(RecommendationRequest request) {
        return recommendCropsForFarmer(null, request);
    }

    public RecommendationResponse recommendCropsForFarmer(Long userId, RecommendationRequest request) {
        FarmDto farm = null;
        if (userId != null) {
            try {
                farm = farmService.getFarmByUserId(userId);
            } catch (Exception ignored) {}
        }

        String district = request != null ? request.getDistrict() : null;
        String soilType = request != null ? request.getSoilType() : null;
        String season = request != null ? request.getSeason() : null;
        Double landArea = request != null ? request.getLandArea() : null;
        String waterAvail = request != null ? request.getWaterAvailability() : null;

        FarmPredictionBundleDto bundle = recommendationEngineService.buildPredictionBundle(
                farm, null, soilType, district, season, landArea, waterAvail, null);

        RecommendationResponse response = new RecommendationResponse();
        response.setCalculatedAt(bundle.getCalculatedAt());
        response.setWeather(bundle.getWeather());
        response.setParametersUsed(bundle.getParametersUsed());
        response.setFarmProfileImpacts(bundle.getFarmProfileImpacts());
        response.setMissingDataNotices(bundle.getMissingDataNotices());
        response.setRankedCrops(bundle.getRecommendations());

        List<FarmPredictionBundleDto.CropSuitabilityItem> recs = bundle.getRecommendations();
        if (recs != null && !recs.isEmpty()) {
            FarmPredictionBundleDto.CropSuitabilityItem top = recs.get(0);
            response.setPrimaryCrop(top.getCropName());
            response.setLocalNameMr(top.getLocalNameMr());
            response.setLocalNameHi(top.getLocalNameHi());
            response.setConfidenceScore(top.getSuitabilityScore());
            response.setEstimatedModalPrice(top.getExpectedModalPrice());
            if (top.getExpectedYieldPerAcreMin() != null && top.getExpectedYieldPerAcreMax() != null) {
                response.setExpectedYieldPerAcre(Math.round(((top.getExpectedYieldPerAcreMin() + top.getExpectedYieldPerAcreMax()) / 2.0) * 10.0) / 10.0);
            }
            if (top.getEstimatedGrossRevenueMin() != null && top.getEstimatedGrossRevenueMax() != null) {
                response.setEstimatedGrossRevenue((double) Math.round((top.getEstimatedGrossRevenueMin() + top.getEstimatedGrossRevenueMax()) / 2.0));
            }
            response.setDemandOutlook(top.getDemandStatusCode() != null ? top.getDemandStatusCode() : "UNAVAILABLE");
            response.setRiskLevel(Boolean.TRUE.equals(top.getUnfavorableMarket()) ? "HIGH" : (top.getSuitabilityScore() >= 80 ? "LOW" : "MEDIUM"));
            response.setReasoning("Ranked by agronomic suitability (" + top.getSuitabilityScore() + "%) and historical AGMARKNET economics.");

            List<String> alts = new ArrayList<>();
            for (int i = 1; i < Math.min(4, recs.size()); i++) {
                alts.add(recs.get(i).getCropName());
            }
            response.setAlternativeCrops(alts);
        }

        return response;
    }
}
