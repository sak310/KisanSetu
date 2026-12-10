package com.kisansetu.controller;

import com.kisansetu.dto.FarmDto;
import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.FarmService;
import com.kisansetu.service.WeatherService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/weather")
public class WeatherController {

    @Autowired
    private WeatherService weatherService;

    @Autowired
    private FarmService farmService;

    @GetMapping
    public ResponseEntity<WeatherService.DistrictWeather> getWeather(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(required = false) String district) {
        String targetDistrict = (district != null && !district.trim().isEmpty()) ? district.trim() : null;
        if (targetDistrict == null && userPrincipal != null) {
            try {
                FarmDto farm = farmService.getFarmByUserId(userPrincipal.getId());
                if (farm != null && farm.getDistrict() != null && !farm.getDistrict().trim().isEmpty()) {
                    targetDistrict = farm.getDistrict().trim();
                }
            } catch (Exception ignored) {
                // Fall back to default district if profile not found
            }
        }
        return ResponseEntity.ok(weatherService.getWeatherForDistrict(targetDistrict != null ? targetDistrict : "Pune"));
    }
}

