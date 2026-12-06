package com.kisansetu.controller;

import com.kisansetu.dto.RecommendationRequest;
import com.kisansetu.dto.RecommendationResponse;
import com.kisansetu.service.RecommendationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/recommendation")
public class RecommendationController {

    @Autowired
    private RecommendationService recommendationService;

    @GetMapping
    public ResponseEntity<RecommendationResponse> getRecommendation(
            @RequestParam(required = false, defaultValue = "Pune") String district,
            @RequestParam(required = false, defaultValue = "Medium Black Soil") String soilType,
            @RequestParam(required = false, defaultValue = "Rabi") String season,
            @RequestParam(required = false, defaultValue = "5.0") Double landArea,
            @RequestParam(required = false, defaultValue = "Drip System") String waterAvailability) {

        RecommendationRequest req = new RecommendationRequest();
        req.setDistrict(district);
        req.setSoilType(soilType);
        req.setSeason(season);
        req.setLandArea(landArea);
        req.setWaterAvailability(waterAvailability);

        return ResponseEntity.ok(recommendationService.recommendCrops(req));
    }

    @PostMapping
    public ResponseEntity<RecommendationResponse> postRecommendation(@RequestBody RecommendationRequest req) {
        return ResponseEntity.ok(recommendationService.recommendCrops(req));
    }

    @GetMapping("/predict-price")
    public ResponseEntity<Map<String, Object>> predictPrice(
            @RequestParam(defaultValue = "Onion") String crop,
            @RequestParam(defaultValue = "Pune") String district,
            @RequestParam(defaultValue = "5") int monthsAhead) {

        Double predictedPrice = recommendationService.predictCropPrice(crop, district, monthsAhead);
        Map<String, Object> map = Collections.singletonMap("predictedModalPrice", predictedPrice);
        return ResponseEntity.ok(map);
    }
}

