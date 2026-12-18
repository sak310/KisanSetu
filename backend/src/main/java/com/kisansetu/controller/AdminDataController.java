package com.kisansetu.controller;

import com.kisansetu.entity.CropMaster;
import com.kisansetu.entity.DataImportLog;
import com.kisansetu.entity.DistrictMaster;
import com.kisansetu.entity.HistoricalCropProduction;
import com.kisansetu.entity.MandiMaster;
import com.kisansetu.repository.*;
import com.kisansetu.service.HistoricalDataWarehouseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

/**
 * Developer/admin backend data management endpoints for monitoring 5-year warehouse coverage,
 * inspecting missing months/years, retrying failed imports, and uploading CSV/XLSX datasets.
 * Secured strictly with ROLE_ADMIN in SecurityConfig and method security.
 */
@RestController
@RequestMapping("/api/v1/admin/data")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDataController {

    @Autowired
    private CropMasterRepository cropMasterRepository;

    @Autowired
    private DistrictMasterRepository districtMasterRepository;

    @Autowired
    private MandiMasterRepository mandiMasterRepository;

    @Autowired
    private HistoricalMarketPriceRepository priceRepository;

    @Autowired
    private HistoricalMarketArrivalRepository arrivalRepository;

    @Autowired
    private HistoricalCropProductionRepository productionRepository;

    @Autowired
    private DataImportLogRepository importLogRepository;

    @Autowired
    private HistoricalDataWarehouseService warehouseService;

    @Value("${kisansetu.market.api-key:}")
    private String apiKey;

    @Value("${kisansetu.market.historical-resource-id:35985678-0d79-46b4-9ed6-6f13308a1d24}")
    private String historicalResourceId;

    @GetMapping("/crops")
    public ResponseEntity<List<CropMaster>> listWarehouseCrops() {
        return ResponseEntity.ok(cropMasterRepository.findByActiveStatusTrueOrderByStandardizedNameAsc());
    }

    @GetMapping("/districts")
    public ResponseEntity<Map<String, Object>> listDistrictsAndMandis() {
        List<DistrictMaster> districts = districtMasterRepository.findByStateNameIgnoreCaseOrderByDistrictNameAsc("Maharashtra");
        List<MandiMaster> mandis = mandiMasterRepository.findAll();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("districtCount", districts.size());
        body.put("mandiCount", mandis.size());
        body.put("districts", districts);
        return ResponseEntity.ok(body);
    }

    @GetMapping("/coverage")
    public ResponseEntity<Map<String, Object>> getCoverageMatrix() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("uniqueCropsInMaster", cropMasterRepository.count());
        out.put("cropsWithMarketPrices", priceRepository.countDistinctCrops());
        out.put("totalDistricts", districtMasterRepository.count());
        out.put("totalMandis", mandiMasterRepository.count());
        out.put("totalMarketPriceRecords", priceRepository.count());
        out.put("totalMarketArrivalRecords", arrivalRepository.count());
        out.put("totalCropProductionRecords", productionRepository.count());

        List<Map<String, Object>> byYear = new ArrayList<>();
        for (Object[] row : priceRepository.summarizeByYear()) {
            Map<String, Object> ym = new LinkedHashMap<>();
            Integer y = ((Number) row[0]).intValue();
            ym.put("year", y);
            ym.put("isCurrentYear", y >= HistoricalDataWarehouseService.CURRENT_YEAR);
            ym.put("recordCount", ((Number) row[1]).longValue());
            ym.put("minDate", row[2]);
            ym.put("maxDate", row[3]);
            byYear.add(ym);
        }
        out.put("marketPricesByYear", byYear);
        if (!byYear.isEmpty()) {
            out.put("earliestMarketDate", byYear.get(0).get("minDate"));
            out.put("latestMarketDate", byYear.get(byYear.size() - 1).get("maxDate"));
        }

        List<Map<String, Object>> arrivalsByYear = new ArrayList<>();
        for (Object[] row : arrivalRepository.summarizeByYear()) {
            Map<String, Object> ym = new LinkedHashMap<>();
            ym.put("year", ((Number) row[0]).intValue());
            ym.put("recordCount", ((Number) row[1]).longValue());
            arrivalsByYear.add(ym);
        }
        out.put("marketArrivalsByYear", arrivalsByYear);

        List<Map<String, Object>> prodByYear = new ArrayList<>();
        for (Object[] row : productionRepository.summarizeByAgriculturalYear()) {
            Map<String, Object> ym = new LinkedHashMap<>();
            ym.put("agriculturalYear", row[0]);
            ym.put("recordCount", ((Number) row[1]).longValue());
            prodByYear.add(ym);
        }
        out.put("cropProductionByYear", prodByYear);

        Map<String, Map<Integer, Long>> cropYearCounts = new LinkedHashMap<>();
        for (Object[] row : priceRepository.summarizeCoverageByCropAndYear()) {
            String cname = String.valueOf(row[0]);
            Integer yr = ((Number) row[1]).intValue();
            Long cnt = ((Number) row[2]).longValue();
            cropYearCounts.computeIfAbsent(cname, k -> new TreeMap<>()).put(yr, cnt);
        }
        List<Map<String, Object>> cropCoverage = new ArrayList<>();
        for (Map.Entry<String, Map<Integer, Long>> e : cropYearCounts.entrySet()) {
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("crop", e.getKey());
            cm.put("yearCounts", e.getValue());
            List<Integer> missing5Yr = new ArrayList<>();
            for (int y = 2021; y <= 2025; y++) {
                if (!e.getValue().containsKey(y)) missing5Yr.add(y);
            }
            cm.put("missingTargetYears", missing5Yr);
            cropCoverage.add(cm);
        }
        out.put("cropYearCoverage", cropCoverage);
        return ResponseEntity.ok(out);
    }

    @GetMapping("/imports")
    public ResponseEntity<List<DataImportLog>> listImportLogs(
            @RequestParam(required = false) String status) {
        if (status != null && !status.trim().isEmpty()) {
            return ResponseEntity.ok(importLogRepository.findByImportStatusOrderByImportedAtDesc(status.trim()));
        }
        return ResponseEntity.ok(importLogRepository.findTop50ByOrderByImportedAtDesc());
    }

    @GetMapping("/production")
    public ResponseEntity<List<HistoricalCropProduction>> queryProduction(
            @RequestParam(defaultValue = "Pune") String district,
            @RequestParam(required = false) String crop) {
        if (crop != null && !crop.trim().isEmpty()) {
            return ResponseEntity.ok(productionRepository.findByDistrictAndCropOrderByYearDesc(district.trim(), crop.trim()));
        }
        return ResponseEntity.ok(productionRepository.findByDistrictNameOrderByYearDesc(district.trim()));
    }

    @PostMapping("/retry-sync")
    public ResponseEntity<Map<String, Object>> retrySyncFromSource(
            @RequestParam(defaultValue = "3") int pages) {
        HistoricalDataWarehouseService.WarehouseImportStats stats =
                warehouseService.syncRecentFromDataGov(apiKey, historicalResourceId, pages);
        return ResponseEntity.ok(toResponseMap(stats));
    }

    @PostMapping("/import-mandi")
    public ResponseEntity<Map<String, Object>> importMandiFile(@RequestParam("file") MultipartFile file) throws Exception {
        String name = file.getOriginalFilename() != null ? file.getOriginalFilename() : "upload.csv";
        HistoricalDataWarehouseService.WarehouseImportStats stats =
                warehouseService.ingestMandiStream(file.getInputStream(), name, "ADMIN_UPLOAD_MANDI");
        return ResponseEntity.ok(toResponseMap(stats));
    }

    @PostMapping("/import-production")
    public ResponseEntity<Map<String, Object>> importProductionFile(@RequestParam("file") MultipartFile file) throws Exception {
        String name = file.getOriginalFilename() != null ? file.getOriginalFilename() : "production.csv";
        HistoricalDataWarehouseService.WarehouseImportStats stats =
                warehouseService.ingestProductionStream(file.getInputStream(), name, "ADMIN_UPLOAD_DES");
        return ResponseEntity.ok(toResponseMap(stats));
    }

    private Map<String, Object> toResponseMap(HistoricalDataWarehouseService.WarehouseImportStats s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("fetched", s.fetched);
        m.put("importedPrices", s.importedPrices);
        m.put("importedArrivals", s.importedArrivals);
        m.put("importedProduction", s.importedProduction);
        m.put("skippedDuplicates", s.skippedDuplicates);
        m.put("rejectedInvalid", s.rejectedInvalid);
        m.put("rejectedSamples", s.rejectedSamples);
        m.put("minDate", s.minDate);
        m.put("maxDate", s.maxDate);
        return m;
    }
}

