package com.kisansetu.controller;

import com.kisansetu.entity.FarmerDiseaseAnalysis;
import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.PlantDiseaseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/farmer/diseases")
public class PlantDiseaseController {

    @Autowired
    private PlantDiseaseService diseaseService;

    @GetMapping("/model-info")
    public ResponseEntity<Map<String, Object>> getModelInfo() {
        return ResponseEntity.ok(diseaseService.getModelMetadataAndMetrics());
    }

    @PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> analyzeImage(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "currentCropId", required = false) Long currentCropId,
            @RequestParam(value = "selectedCrop", required = false) String selectedCrop) {
        return ResponseEntity.ok(diseaseService.analyzeUploadedImage(principal.getId(), file, currentCropId, selectedCrop));
    }

    @GetMapping("/history")
    public ResponseEntity<List<Map<String, Object>>> getHistory(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(diseaseService.getDiseaseHistory(principal.getId()));
    }

    @PutMapping("/history/{id}/feedback")
    public ResponseEntity<FarmerDiseaseAnalysis> submitFeedback(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(diseaseService.saveFeedback(principal.getId(), id, body != null ? body.get("feedback") : null));
    }

    @GetMapping("/image/{id}")
    public ResponseEntity<byte[]> getProtectedImage(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        PlantDiseaseService.ProtectedImagePayload img = diseaseService.getProtectedImage(principal.getId(), id);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(img.contentType))
                .body(img.bytes);
    }
}
