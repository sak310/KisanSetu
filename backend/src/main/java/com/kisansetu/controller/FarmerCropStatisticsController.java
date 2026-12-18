package com.kisansetu.controller;

import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.CropStatisticsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/farmer/crop-statistics")
@PreAuthorize("hasAnyRole('FARMER','ADMIN')")
public class FarmerCropStatisticsController {

    @Autowired
    private CropStatisticsService cropStatisticsService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getDefaultOrSelectedCropStatistics(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String crop,
            @RequestParam(required = false, defaultValue = "false") boolean includeDemo) {
        return ResponseEntity.ok(cropStatisticsService.getCropStatisticsForFarmer(principal.getId(), crop, includeDemo));
    }

    @GetMapping("/{cropId}")
    public ResponseEntity<Map<String, Object>> getCropStatisticsByIdOrName(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String cropId,
            @RequestParam(required = false, defaultValue = "false") boolean includeDemo) {
        return ResponseEntity.ok(cropStatisticsService.getCropStatisticsForFarmer(principal.getId(), cropId, includeDemo));
    }

    @GetMapping("/{cropId}/districts")
    public ResponseEntity<Map<String, Object>> getCropDistrictStatistics(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String cropId,
            @RequestParam(required = false, defaultValue = "false") boolean includeDemo) {
        return ResponseEntity.ok(cropStatisticsService.getDistrictStatisticsForCrop(principal.getId(), cropId, includeDemo));
    }
}
