package com.kisansetu.controller;

import com.kisansetu.dto.FarmDto;
import com.kisansetu.security.UserPrincipal;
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
}

