package com.kisansetu.controller;

import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.dto.MarketPriceDto;
import com.kisansetu.entity.CropMaster;
import com.kisansetu.entity.HistoricalCropProduction;
import com.kisansetu.entity.Market;
import com.kisansetu.entity.MarketSyncStatus;
import com.kisansetu.service.AgmarknetCsvImportService;
import com.kisansetu.service.DataGovMarketSyncService;
import com.kisansetu.service.MarketRecordIngestionService;
import com.kisansetu.service.MarketService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class MarketController {

    @Autowired
    private MarketService marketService;

    @Autowired
    private DataGovMarketSyncService dataGovMarketSyncService;

    @Autowired
    private AgmarknetCsvImportService agmarknetCsvImportService;

    @GetMapping("/markets")
    public ResponseEntity<List<Market>> getMarkets(@RequestParam(required = false) String district) {
        if (district != null && !district.trim().isEmpty()) {
            return ResponseEntity.ok(marketService.getMarketsByDistrict(district.trim()));
        }
        return ResponseEntity.ok(marketService.getAllMarkets());
    }

    @GetMapping("/market/prices/current")
    public ResponseEntity<List<MarketPriceDto>> getCurrentMarketPrices() {
        return ResponseEntity.ok(marketService.getRecentMarketPrices());
    }

    @GetMapping("/market/prices/crop/{cropId}")
    public ResponseEntity<List<MarketPriceDto>> getPricesByCrop(@PathVariable Long cropId) {
        return ResponseEntity.ok(marketService.getPricesByCrop(cropId));
    }

    @GetMapping("/market/analysis")
    public ResponseEntity<MarketAnalysisDto> getMarketAnalysis(
            @RequestParam(defaultValue = "Onion") String crop,
            @RequestParam(defaultValue = "Pune") String district,
            @RequestParam(required = false) String variety,
            @RequestParam(required = false) String sowingDate,
            @RequestParam(defaultValue = "5") int months) {
        if (sowingDate != null && !sowingDate.trim().isEmpty()) {
            java.time.LocalDate sow = MarketRecordIngestionService.parseDate(sowingDate.trim());
            if (sow != null) {
                int estDuration = com.kisansetu.service.AgronomicCatalog.getProfile(crop).durationDays;
                return ResponseEntity.ok(marketService.analyzeCropMarketForHarvest(crop, district, variety, sow, estDuration, months));
            }
        }
        return ResponseEntity.ok(marketService.analyzeCropMarket(crop, district, variety, months));
    }

    @GetMapping("/market/sync/status")
    public ResponseEntity<MarketSyncStatus> getSyncStatus() {
        MarketSyncStatus status = dataGovMarketSyncService.getLatestSyncStatus();
        return status != null ? ResponseEntity.ok(status) : ResponseEntity.noContent().build();
    }

    @PostMapping("/market/sync")
    public ResponseEntity<MarketSyncStatus> triggerMarketSync(
            @RequestParam(defaultValue = "false") boolean force) {
        return ResponseEntity.ok(dataGovMarketSyncService.syncDailyPrices(force));
    }

    @PostMapping("/market/import-csv")
    public ResponseEntity<Map<String, Object>> importOfficialCsv(@RequestParam("file") MultipartFile file) throws Exception {
        MarketRecordIngestionService.IngestionResult result = agmarknetCsvImportService.importCsvStream(
                file.getInputStream(), "AGMARKNET_UPLOADED_CSV");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fetched", result.fetched);
        body.put("inserted", result.inserted);
        body.put("skippedDuplicates", result.skippedDuplicates);
        body.put("rejectedInvalid", result.rejectedInvalid);
        body.put("latestReportingDate", result.latestReportingDate);
        return ResponseEntity.ok(body);
    }

    @GetMapping("/market/crops-all")
    public ResponseEntity<List<CropMaster>> getAllWarehouseCrops() {
        return ResponseEntity.ok(marketService.getAllWarehouseCrops());
    }

    @GetMapping("/market/production")
    public ResponseEntity<List<HistoricalCropProduction>> getDistrictProduction(
            @RequestParam(defaultValue = "Pune") String district,
            @RequestParam(required = false) String crop) {
        return ResponseEntity.ok(marketService.getDistrictProduction(district, crop));
    }
}
