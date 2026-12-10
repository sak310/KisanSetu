package com.kisansetu.controller;

import com.kisansetu.dto.FarmDto;
import com.kisansetu.dto.FarmPredictionBundleDto;
import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.CropRecommendationEngineService;
import com.kisansetu.service.FarmService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/v1/farmer/farm", "/api/v1/farm"})
public class FarmController {

    @Autowired
    private FarmService farmService;

    @Autowired
    private CropRecommendationEngineService recommendationEngineService;

    @GetMapping
    public ResponseEntity<FarmDto> getFarm(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        FarmDto farm = farmService.getFarmByUserId(userPrincipal.getId());
        return ResponseEntity.ok(farm);
    }

    @PostMapping
    public ResponseEntity<FarmDto> createOrUpdateFarm(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FarmDto farmDto) {
        FarmDto saved = farmService.saveOrUpdateFarm(userPrincipal.getId(), farmDto);
        return ResponseEntity.ok(saved);
    }

    @PutMapping
    public ResponseEntity<FarmDto> updateFarm(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FarmDto farmDto) {
        FarmDto saved = farmService.saveOrUpdateFarm(userPrincipal.getId(), farmDto);
        return ResponseEntity.ok(saved);
    }

    @GetMapping("/predictions")
    public ResponseEntity<FarmPredictionBundleDto> getFarmPredictions(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) Integer months) {
        FarmDto farm = farmService.getFarmByUserId(userPrincipal.getId());
        FarmPredictionBundleDto bundle = recommendationEngineService.buildPredictionBundle(
                farm, crop, null, null, null, null, null, months);
        return ResponseEntity.ok(bundle);
    }
}

