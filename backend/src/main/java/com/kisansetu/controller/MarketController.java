package com.kisansetu.controller;

import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.dto.MarketPriceDto;
import com.kisansetu.dto.MlMarketFeatureDto;
import com.kisansetu.entity.CropMaster;
import com.kisansetu.entity.HistoricalCropProduction;
import com.kisansetu.entity.Market;
import com.kisansetu.entity.MarketSyncStatus;
import com.kisansetu.service.AgmarknetCsvImportService;
import com.kisansetu.service.DataGovMarketSyncService;
import com.kisansetu.service.MarketRecordIngestionService;
import com.kisansetu.service.MarketService;
import com.kisansetu.service.MlDatasetService;
import com.kisansetu.service.NearbyMandiService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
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

    @Autowired
    private MlDatasetService mlDatasetService;

    @Autowired(required = false)
    private NearbyMandiService nearbyMandiService;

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

    @GetMapping("/market/filters")
    public ResponseEntity<Map<String, Object>> getMarketFilters(
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String crop) {
        return ResponseEntity.ok(marketService.getFilterMetadata(state, district, crop));
    }

    @GetMapping("/market/records")
    public ResponseEntity<List<Map<String, Object>>> getMarketRecords(
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String mandi,
            @RequestParam(required = false) String variety,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(defaultValue = "100") int limit) {
        LocalDate from = MarketRecordIngestionService.parseDate(fromDate);
        LocalDate to = MarketRecordIngestionService.parseDate(toDate);
        return ResponseEntity.ok(marketService.getFilteredMarketRecords(crop, state, district, mandi, variety, from, to, limit));
    }

    @GetMapping("/market/ml-dataset")
    public ResponseEntity<?> getMlDataset(
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String mandi,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(defaultValue = "200") int limit,
            @RequestParam(defaultValue = "json") String format) {
        LocalDate from = MarketRecordIngestionService.parseDate(fromDate);
        LocalDate to = MarketRecordIngestionService.parseDate(toDate);
        List<MlMarketFeatureDto> rows = mlDatasetService.buildFeatures(crop, state, district, mandi, from, to, limit);
        if ("csv".equalsIgnoreCase(format)) {
            String csv = mlDatasetService.toCsv(rows);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"kisansetu_agmarknet_ml_dataset.csv\"")
                    .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                    .body(csv);
        }
        return ResponseEntity.ok(rows);
    }

    @GetMapping("/market/analysis")
    public ResponseEntity<MarketAnalysisDto> getMarketAnalysis(
            @RequestParam(defaultValue = "Onion") String crop,
            @RequestParam(required = false) String state,
            @RequestParam(defaultValue = "Pune") String district,
            @RequestParam(required = false) String mandi,
            @RequestParam(required = false) String variety,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(required = false) String sowingDate,
            @RequestParam(defaultValue = "5") int months) {
        LocalDate from = MarketRecordIngestionService.parseDate(fromDate);
        LocalDate to = MarketRecordIngestionService.parseDate(toDate);
        if (sowingDate != null && !sowingDate.trim().isEmpty()) {
            LocalDate sow = MarketRecordIngestionService.parseDate(sowingDate.trim());
            if (sow != null) {
                int estDuration = com.kisansetu.service.AgronomicCatalog.getProfile(crop).durationDays;
                return ResponseEntity.ok(marketService.analyzeCropMarketForHarvest(
                        crop, state, district, mandi, variety, sow, estDuration, months, from, to));
            }
        }
        return ResponseEntity.ok(marketService.analyzeCropMarket(crop, state, district, mandi, variety, from, to, months));
    }

    @GetMapping("/market/sync/status")
    public ResponseEntity<MarketSyncStatus> getSyncStatus() {
        MarketSyncStatus status = dataGovMarketSyncService.getLatestSyncStatus();
        return status != null ? ResponseEntity.ok(status) : ResponseEntity.noContent().build();
    }

    @PostMapping("/market/sync")
    public ResponseEntity<MarketSyncStatus> triggerMarketSync(
            @RequestParam(defaultValue = "false") boolean force,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String market,
            @RequestParam(required = false) String commodity,
            @RequestParam(required = false) String variety,
            @RequestParam(required = false) String date) {
        return ResponseEntity.ok(dataGovMarketSyncService.syncDailyPrices(force, state, district, market, commodity, variety, date));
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

    @GetMapping("/market/nearby")
    public ResponseEntity<Map<String, Object>> getNearbyMandis(
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String taluka,
            @RequestParam(required = false) String village,
            @RequestParam(required = false) String pincode,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lon,
            @RequestParam(defaultValue = "150") double radiusKm,
            @RequestParam(defaultValue = "15") int limit) {
        if (nearbyMandiService == null) {
            return ResponseEntity.ok(java.util.Collections.singletonMap("mandis", java.util.Collections.emptyList()));
        }
        return ResponseEntity.ok(nearbyMandiService.findNearbyMandis(
                crop, district, taluka, village, pincode, lat, lon, radiusKm, limit));
    }
}
