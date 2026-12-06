package com.kisansetu.controller;

import com.kisansetu.dto.CropDto;
import com.kisansetu.dto.CropHistoryDto;
import com.kisansetu.dto.FarmDto;
import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.CropService;
import com.kisansetu.service.FarmService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class CropController {

    @Autowired
    private CropService cropService;

    @Autowired
    private FarmService farmService;

    @GetMapping("/crops")
    public ResponseEntity<List<CropDto>> getAllCrops() {
        return ResponseEntity.ok(cropService.getAllCrops());
    }

    @GetMapping("/farmer/crops/history")
    public ResponseEntity<List<CropHistoryDto>> getFarmerCropHistory(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        FarmDto farm = farmService.getFarmByUserId(userPrincipal.getId());
        return ResponseEntity.ok(cropService.getCropHistoryByFarmId(farm.getId()));
    }

    @PostMapping("/farmer/crops/history")
    public ResponseEntity<CropHistoryDto> addFarmerCropHistory(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody CropHistoryDto historyDto) {
        FarmDto farm = farmService.getFarmByUserId(userPrincipal.getId());
        return ResponseEntity.ok(cropService.addCropHistory(farm.getId(), historyDto));
    }
}

