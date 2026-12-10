package com.kisansetu.controller;

import com.kisansetu.dto.RecommendationRequest;
import com.kisansetu.dto.RecommendationResponse;
import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.RecommendationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String soilType,
            @RequestParam(required = false) String season,
            @RequestParam(required = false) Double landArea,
            @RequestParam(required = false) String waterAvailability) {

        RecommendationRequest req = new RecommendationRequest();
        req.setDistrict(district);
        req.setSoilType(soilType);
        req.setSeason(season);
        req.setLandArea(landArea);
        req.setWaterAvailability(waterAvailability);

        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        return ResponseEntity.ok(recommendationService.recommendCropsForFarmer(userId, req));
    }

    @PostMapping
    public ResponseEntity<RecommendationResponse> postRecommendation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody RecommendationRequest req) {
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        return ResponseEntity.ok(recommendationService.recommendCropsForFarmer(userId, req));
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
