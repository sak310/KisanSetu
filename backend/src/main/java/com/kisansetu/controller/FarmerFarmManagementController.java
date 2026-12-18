package com.kisansetu.controller;

import com.kisansetu.entity.*;
import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.FarmerCropLifecycleService;
import com.kisansetu.service.FarmerGuidanceAndAlertsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/farmer")
public class FarmerFarmManagementController {

    @Autowired
    private FarmerCropLifecycleService lifecycleService;

    @Autowired
    private FarmerGuidanceAndAlertsService guidanceService;

    // 1. Current Crops Management
    @GetMapping("/crops/current")
    public ResponseEntity<List<FarmerCurrentCrop>> getCurrentCrops(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(lifecycleService.getCurrentCrops(principal.getId()));
    }

    @PostMapping("/crops/current")
    public ResponseEntity<FarmerCurrentCrop> addCurrentCrop(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(lifecycleService.addCurrentCrop(principal.getId(), body));
    }

    @PutMapping("/crops/current/{id}")
    public ResponseEntity<FarmerCurrentCrop> updateCurrentCrop(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(lifecycleService.updateCurrentCrop(principal.getId(), id, body));
    }

    @DeleteMapping("/crops/current/{id}")
    public ResponseEntity<Map<String, Object>> deleteCurrentCrop(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        lifecycleService.deleteCurrentCrop(principal.getId(), id);
        return ResponseEntity.ok(java.util.Collections.singletonMap("deleted", Boolean.TRUE));
    }

    @PostMapping("/crops/current/{id}/harvest")
    public ResponseEntity<Map<String, Object>> markCropHarvested(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body) {
        return ResponseEntity.ok(lifecycleService.markCropHarvested(principal.getId(), id, body));
    }

    // 2. Previous Crops History
    @GetMapping("/crops/previous")
    public ResponseEntity<Map<String, Object>> getPreviousCrops(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(lifecycleService.getPreviousCropsSummary(principal.getId()));
    }

    @PostMapping("/crops/previous")
    public ResponseEntity<FarmerPreviousCrop> addPreviousCrop(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(lifecycleService.addPreviousCrop(principal.getId(), body));
    }

    // 3. Farming Progress Pie Chart
    @GetMapping("/crops/progress")
    public ResponseEntity<Map<String, Object>> getFarmingProgress(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(lifecycleService.getFarmingProgress(principal.getId()));
    }

    // 4. Unified Crop Updates, Irrigation Schedules, Fertilizer Guidance & Health Alerts
    @GetMapping("/farm-guidance")
    public ResponseEntity<Map<String, Object>> getFarmGuidance(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(guidanceService.buildUnifiedFarmGuidance(principal.getId()));
    }

    @PutMapping("/alerts/{id}/resolve")
    public ResponseEntity<FarmerCropAlert> resolveAlert(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(guidanceService.resolveAlert(principal.getId(), id));
    }

    // 5. Irrigation Logs
    @GetMapping("/irrigation/logs")
    public ResponseEntity<List<FarmerIrrigationLog>> getIrrigationLogs(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(lifecycleService.getIrrigationLogs(principal.getId()));
    }

    @PostMapping("/irrigation/logs")
    public ResponseEntity<FarmerIrrigationLog> addIrrigationLog(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(lifecycleService.addIrrigationLog(principal.getId(), body));
    }

    @PutMapping("/irrigation/logs/{id}/complete")
    public ResponseEntity<FarmerIrrigationLog> completeIrrigation(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(lifecycleService.markIrrigationCompleted(principal.getId(), id));
    }

    // 6. Fertilizer Logs
    @GetMapping("/fertilizer/logs")
    public ResponseEntity<List<FarmerFertilizerLog>> getFertilizerLogs(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(lifecycleService.getFertilizerLogs(principal.getId()));
    }

    @PostMapping("/fertilizer/logs")
    public ResponseEntity<FarmerFertilizerLog> addFertilizerLog(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(lifecycleService.addFertilizerLog(principal.getId(), body));
    }
}
