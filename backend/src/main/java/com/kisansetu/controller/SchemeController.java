package com.kisansetu.controller;

import com.kisansetu.dto.SchemeDto;
import com.kisansetu.service.SchemeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/schemes")
public class SchemeController {

    @Autowired
    private SchemeService schemeService;

    @GetMapping
    public ResponseEntity<List<SchemeDto>> getSchemes(@RequestParam(required = false) String category) {
        return ResponseEntity.ok(schemeService.getSchemes(category));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SchemeDto> getSchemeById(@PathVariable Long id) {
        return ResponseEntity.ok(schemeService.getSchemeById(id));
    }

    @GetMapping("/offices/nearby")
    public ResponseEntity<java.util.Map<String, Object>> getNearbyAgricultureOffices(
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String village,
            @RequestParam(required = false) String pincode,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lon,
            @RequestParam(defaultValue = "8") int limit) {
        return ResponseEntity.ok(schemeService.getNearbyAgricultureOffices(district, village, pincode, lat, lon, limit));
    }

    @GetMapping("/sources-status")
    public ResponseEntity<java.util.Map<String, Object>> getSchemeSourcesStatus() {
        return ResponseEntity.ok(schemeService.getSchemeSourcesStatus());
    }
}

