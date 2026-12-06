package com.kisansetu.controller;

import com.kisansetu.dto.CropLossRequest;
import com.kisansetu.dto.CropLossResponse;
import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.CropLossService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/v1/crop-loss")
public class CropLossController {

    @Autowired
    private CropLossService cropLossService;

    @PostMapping("/apply")
    public ResponseEntity<CropLossResponse> applyForCropLoss(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CropLossRequest request) {
        CropLossResponse response = cropLossService.submitApplication(userPrincipal.getId(), request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/my-applications")
    public ResponseEntity<List<CropLossResponse>> getMyApplications(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<CropLossResponse> list = cropLossService.getMyApplications(userPrincipal.getId());
        return ResponseEntity.ok(list);
    }
}

