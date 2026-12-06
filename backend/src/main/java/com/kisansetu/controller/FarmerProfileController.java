package com.kisansetu.controller;

import com.kisansetu.dto.FarmerProfileDto;
import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.FarmerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/farmer/profile")
public class FarmerProfileController {

    @Autowired
    private FarmerService farmerService;

    @GetMapping
    public ResponseEntity<FarmerProfileDto> getProfile(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        FarmerProfileDto profile = farmerService.getProfileByUserId(userPrincipal.getId());
        return ResponseEntity.ok(profile);
    }

    @PutMapping
    public ResponseEntity<FarmerProfileDto> updateProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FarmerProfileDto updateDto) {
        FarmerProfileDto updated = farmerService.updateProfile(userPrincipal.getId(), updateDto);
        return ResponseEntity.ok(updated);
    }
}

