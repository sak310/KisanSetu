package com.kisansetu.service;

import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.dto.RecommendationRequest;
import com.kisansetu.dto.RecommendationResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Arrays;

@Service
public class RecommendationService implements MlPredictionService {

    @Autowired
    private MarketService marketService;

    @Value("${kisansetu.ml.enabled:false}")
    private boolean mlEnabled;

    @Value("${kisansetu.ml.service-url:http://localhost:5000/api/v1}")
    private String mlServiceUrl;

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
        if (mlEnabled) {
            // Future Phase 3 Python ML REST invocation hook:
            // return restTemplate.postForObject(mlServiceUrl + "/recommend/crop", request, RecommendationResponse.class);
        }

        // Phase 2 Rule-Based Agricultural Decision Support Engine
        String season = request.getSeason() != null ? request.getSeason().toLowerCase() : "rabi";
        String soil = request.getSoilType() != null ? request.getSoilType().toLowerCase() : "black";

        RecommendationResponse response = new RecommendationResponse();

        if (season.contains("kharif") || season.contains("monsoon")) {
            if (soil.contains("black") || soil.contains("cotton")) {
                response.setPrimaryCrop("Soybean");
                response.setLocalNameMr("सोयाबीन");
                response.setLocalNameHi("सोयाबीन");
                response.setConfidenceScore(94.5);
                response.setEstimatedModalPrice(4350.0);
                response.setExpectedYieldPerAcre(10.5);
                response.setEstimatedGrossRevenue(45675.0);
                response.setDemandOutlook("HIGH");
                response.setRiskLevel("LOW");
                response.setReasoning("Black soil provides optimal moisture retention required for legume oilseed flowering during monsoon season.");
                response.setAlternativeCrops(Arrays.asList("Cotton", "Maize", "Turmeric"));
            } else {
                response.setPrimaryCrop("Tomato");
                response.setLocalNameMr("टोमॅटो");
                response.setLocalNameHi("टमाटर");
                response.setConfidenceScore(89.0);
                response.setEstimatedModalPrice(3200.0);
                response.setExpectedYieldPerAcre(120.0);
                response.setEstimatedGrossRevenue(384000.0);
                response.setDemandOutlook("VERY_HIGH");
                response.setRiskLevel("MEDIUM");
                response.setReasoning("Loamy soil provides adequate drainage preventing waterlogging during early fruit development.");
                response.setAlternativeCrops(Arrays.asList("Chili", "Groundnut", "Maize"));
            }
        } else if (season.contains("summer") || season.contains("zaid")) {
            response.setPrimaryCrop("Groundnut");
            response.setLocalNameMr("भुईमूग");
            response.setLocalNameHi("मूंगफली");
            response.setConfidenceScore(91.2);
            response.setEstimatedModalPrice(5800.0);
            response.setExpectedYieldPerAcre(12.0);
            response.setEstimatedGrossRevenue(69600.0);
            response.setDemandOutlook("HIGH");
            response.setRiskLevel("LOW");
            response.setReasoning("Warm summer conditions with assured drip irrigation maximize oil content and pod maturity.");
            response.setAlternativeCrops(Arrays.asList("Chili", "Watermelon", "Moong"));
        } else {
            // Default Rabi (Winter)
            response.setPrimaryCrop("Onion");
            response.setLocalNameMr("कांदा");
            response.setLocalNameHi("प्याज");
            response.setConfidenceScore(92.8);
            response.setEstimatedModalPrice(2400.0);
            response.setExpectedYieldPerAcre(85.0);
            response.setEstimatedGrossRevenue(204000.0);
            response.setDemandOutlook("HIGH");
            response.setRiskLevel("MEDIUM");
            response.setReasoning("Favorable cold night temperatures and high projected wholesale market demand across Western Maharashtra APMCs.");
            response.setAlternativeCrops(Arrays.asList("Wheat", "Gram (Chana)", "Garlic"));
        }

        return response;
    }
}

