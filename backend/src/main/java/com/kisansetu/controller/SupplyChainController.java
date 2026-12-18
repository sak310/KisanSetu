package com.kisansetu.controller;

import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.SupplyChainService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/supply-chain")
public class SupplyChainController {

    @Autowired
    private SupplyChainService supplyChainService;

    @GetMapping("/my-current-crops")
    public ResponseEntity<Map<String, Object>> getMyCurrentCrops(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(supplyChainService.getMyCurrentCrops(userPrincipal.getId()));
    }

    @GetMapping("/crop/{cropId}/overview")
    public ResponseEntity<Map<String, Object>> getCropOverview(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long cropId,
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String mandi,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(defaultValue = "false") boolean includeDemo) {
        return ResponseEntity.ok(supplyChainService.getCropOverview(
                userPrincipal.getId(), cropId, crop, state, district, mandi, fromDate, toDate, includeDemo));
    }

    @GetMapping("/crop/{cropId}/price-trend")
    public ResponseEntity<Map<String, Object>> getCropPriceTrend(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long cropId,
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String mandi,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate) {
        return ResponseEntity.ok(supplyChainService.getPriceTrend(
                userPrincipal.getId(), cropId, crop, state, district, mandi, fromDate, toDate));
    }

    @GetMapping("/crop/{cropId}/demand-analysis")
    public ResponseEntity<Map<String, Object>> getCropDemandAnalysis(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long cropId,
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String mandi,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate) {
        return ResponseEntity.ok(supplyChainService.getDemandAnalysis(
                userPrincipal.getId(), cropId, crop, state, district, mandi, fromDate, toDate));
    }

    @GetMapping("/crop/{cropId}/supply-analysis")
    public ResponseEntity<Map<String, Object>> getCropSupplyAnalysis(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long cropId,
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String mandi,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(defaultValue = "false") boolean includeDemo) {
        return ResponseEntity.ok(supplyChainService.getSupplyAnalysis(
                userPrincipal.getId(), cropId, crop, state, district, mandi, fromDate, toDate, includeDemo));
    }

    @GetMapping("/crop/{cropId}/district-analysis")
    public ResponseEntity<Map<String, Object>> getCropDistrictAnalysis(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long cropId,
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String district,
            @RequestParam(defaultValue = "false") boolean includeDemo) {
        return ResponseEntity.ok(supplyChainService.getDistrictAnalysis(
                userPrincipal.getId(), cropId, crop, district, includeDemo));
    }
}
